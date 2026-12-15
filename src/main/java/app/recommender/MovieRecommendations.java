package app.recommender;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class MovieRecommendations {
    private MovieRecommendations() {
    }

    public static List<MovieScore> rank(MovieLens data, int userId, int neighborCount) {
        if (neighborCount < 1) {
            throw new IllegalArgumentException("Neighbor count must be positive");
        }

        List<UserSimilarity> similarities = UserSimilarities.calculate(data, userId);
        if (similarities.isEmpty()) {
            throw new IllegalArgumentException("At least one other user is required");
        }
        Map<Integer, Map<Integer, Rating>> ratingsByUser = MovieLensRatings.latestByUser(data);
        return rankMovies(data, ratingsByUser, similarities, neighborCount);
    }

    public static List<MovieScore> recommendForRatings(
            MovieLens data, Map<Integer, Double> ratings, int neighborCount, int limit) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ratings, "ratings");
        if (neighborCount < 1) {
            throw new IllegalArgumentException("Neighbor count must be positive");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("Result limit must be positive");
        }
        if (ratings.isEmpty()) {
            throw new IllegalArgumentException("At least one movie rating is required");
        }

        Map<Integer, Map<Integer, Rating>> ratingsByUser = MovieLensRatings.latestByUser(data);
        Set<Integer> movieIds = new HashSet<>();
        for (Movie movie : data.movies()) {
            movieIds.add(movie.id());
        }
        Map<Integer, Double> targetRatings = new HashMap<>();
        for (Map.Entry<Integer, Double> entry : ratings.entrySet()) {
            Integer movieId = entry.getKey();
            Double rating = entry.getValue();
            if (movieId == null || rating == null) {
                throw new IllegalArgumentException("Movie IDs and ratings must not be null");
            }
            if (!movieIds.contains(movieId)) {
                throw new IllegalArgumentException("Unknown movie ID: " + movieId);
            }
            Rating.validateRating(rating);
            targetRatings.put(movieId, rating);
        }

        List<UserSimilarity> similarities = UserSimilarities.calculateForRatings(ratingsByUser, targetRatings);
        if (similarities.stream().noneMatch(similarity -> similarity.score() > 0.0)) {
            throw new IllegalArgumentException("No overlap with MovieLens ratings; try other movies");
        }
        return rankMovies(data, ratingsByUser, similarities, neighborCount).stream()
                .filter(score -> !targetRatings.containsKey(score.movie().id()) && score.score() > 0.0)
                .limit(limit)
                .toList();
    }

    private static List<MovieScore> rankMovies(MovieLens data, Map<Integer, Map<Integer, Rating>> ratingsByUser,
            List<UserSimilarity> similarities, int neighborCount) {
        Map<Integer, MovieRanker.ScoreSummary> summaries = new HashMap<>();
        for (Movie movie : data.movies()) {
            summaries.put(movie.id(), new MovieRanker.ScoreSummary());
        }

        int selectedCount = Math.min(neighborCount, similarities.size());
        for (UserSimilarity neighbor : similarities.subList(0, selectedCount)) {
            if (neighbor.score() == 0.0) {
                continue;
            }
            for (Rating rating : ratingsByUser.get(neighbor.userId()).values()) {
                summaries.get(rating.movieId()).add(neighbor.score() * rating.rating());
            }
        }

        List<MovieScore> scores = new ArrayList<>();
        for (Movie movie : data.movies()) {
            scores.add(new MovieScore(movie, summaries.get(movie.id()).average()));
        }
        scores.sort(Comparator.comparingDouble(MovieScore::score).reversed()
                .thenComparing(score -> score.movie().title())
                .thenComparingInt(score -> score.movie().id()));
        return List.copyOf(scores);
    }

    public static MovieRecommendationGroups group(MovieLens data, int userId, int neighborCount, int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Result limit must be positive");
        }
        List<MovieScore> scores = rank(data, userId, neighborCount);
        Set<Integer> ratedIds = new HashSet<>();
        for (Rating rating : data.ratings()) {
            if (rating.userId() == userId) {
                ratedIds.add(rating.movieId());
            }
        }

        List<MovieScore> rated = new ArrayList<>();
        List<MovieScore> unrated = new ArrayList<>();
        for (MovieScore score : scores) {
            List<MovieScore> group = ratedIds.contains(score.movie().id()) ? rated : unrated;
            if (group.size() < limit) {
                group.add(score);
            }
        }
        return new MovieRecommendationGroups(rated, unrated);
    }
}
