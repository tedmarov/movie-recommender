package app.recommender;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class MovieLensRatings {
    private MovieLensRatings() {
    }

    static Map<Integer, Map<Integer, Rating>> latestByUser(MovieLens data) {
        Objects.requireNonNull(data, "data");
        Set<Integer> movieIds = new HashSet<>();
        for (Movie movie : data.movies()) {
            if (!movieIds.add(movie.id())) {
                throw new IllegalArgumentException("Duplicate movie ID: " + movie.id());
            }
        }

        Map<Integer, Map<Integer, Rating>> ratingsByUser = new HashMap<>();
        for (Rating rating : data.ratings()) {
            if (!movieIds.contains(rating.movieId())) {
                throw new IllegalArgumentException("Rating references unknown movie ID: " + rating.movieId());
            }
            Map<Integer, Rating> userRatings =
                    ratingsByUser.computeIfAbsent(rating.userId(), ignored -> new HashMap<>());
            Rating current = userRatings.get(rating.movieId());
            if (current == null || rating.timestamp() > current.timestamp()) {
                userRatings.put(rating.movieId(), rating);
            }
        }

        for (Rating rating : data.ratings()) {
            Rating latest = ratingsByUser.get(rating.userId()).get(rating.movieId());
            if (rating.timestamp() == latest.timestamp() && rating.rating() != latest.rating()) {
                throw new IllegalArgumentException("Conflicting latest ratings for user ID "
                        + rating.userId() + " and movie ID " + rating.movieId()
                        + " at timestamp " + rating.timestamp());
            }
        }
        return ratingsByUser;
    }
}
