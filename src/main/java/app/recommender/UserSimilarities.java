package app.recommender;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class UserSimilarities {
    private UserSimilarities() {
    }

    public static List<UserSimilarity> calculate(MovieLens data, int userId) {
        Map<Integer, Map<Integer, Rating>> ratingsByUser = MovieLensRatings.latestByUser(data);
        Map<Integer, Rating> targetRatings = ratingsByUser.get(userId);
        if (targetRatings == null) {
            throw new IllegalArgumentException("Unknown user ID: " + userId);
        }

        Map<Integer, Double> targetValues = new HashMap<>();
        for (Rating rating : targetRatings.values()) {
            targetValues.put(rating.movieId(), rating.rating());
        }
        return calculate(ratingsByUser, targetValues, userId);
    }

    static List<UserSimilarity> calculateForRatings(
            Map<Integer, Map<Integer, Rating>> ratingsByUser, Map<Integer, Double> targetRatings) {
        return calculate(ratingsByUser, targetRatings, null);
    }

    private static List<UserSimilarity> calculate(
            Map<Integer, Map<Integer, Rating>> ratingsByUser, Map<Integer, Double> targetRatings,
            Integer excludedUserId) {
        List<UserSimilarity> similarities = new ArrayList<>();
        for (Map.Entry<Integer, Map<Integer, Rating>> user : ratingsByUser.entrySet()) {
            if (user.getKey().equals(excludedUserId)) {
                continue;
            }
            double score = 0.0;
            for (Map.Entry<Integer, Double> target : targetRatings.entrySet()) {
                Rating other = user.getValue().get(target.getKey());
                if (other != null) {
                    score += target.getValue() * other.rating();
                }
            }
            similarities.add(new UserSimilarity(user.getKey(), score));
        }
        similarities.sort(Comparator.comparingDouble(UserSimilarity::score).reversed()
                .thenComparingInt(UserSimilarity::userId));
        return List.copyOf(similarities);
    }
}
