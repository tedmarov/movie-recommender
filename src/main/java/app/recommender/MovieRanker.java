package app.recommender;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MovieRanker {
    private MovieRanker() {
    }

    public static List<MovieRanking> rank(MovieLens data) {
        return rank(data, 0);
    }

    public static List<MovieRanking> rank(MovieLens data, int minimumRatings) {
        Objects.requireNonNull(data, "data");
        if (minimumRatings < 0) {
            throw new IllegalArgumentException("Minimum rating count must not be negative");
        }

        Map<Integer, Map<Integer, Rating>> ratingsByUser = MovieLensRatings.latestByUser(data);
        Map<Integer, ScoreSummary> summaries = new HashMap<>();
        for (Movie movie : data.movies()) {
            summaries.put(movie.id(), new ScoreSummary());
        }

        for (Map<Integer, Rating> userRatings : ratingsByUser.values()) {
            for (Rating rating : userRatings.values()) {
                summaries.get(rating.movieId()).add(rating.rating());
            }
        }

        List<MovieRanking> rankings = new ArrayList<>();
        for (Movie movie : data.movies()) {
            ScoreSummary summary = summaries.get(movie.id());
            if (summary.count >= minimumRatings) {
                rankings.add(new MovieRanking(movie, summary.average(), summary.count));
            }
        }

        rankings.sort(Comparator.comparingDouble(MovieRanking::averageRating).reversed()
                .thenComparing(ranking -> ranking.movie().title())
                .thenComparingInt(ranking -> ranking.movie().id()));
        return List.copyOf(rankings);
    }

    static final class ScoreSummary {
        private double sum;
        private int count;

        void add(double score) {
            sum += score;
            count++;
        }

        double average() {
            return count == 0 ? 0.0 : sum / count;
        }
    }
}
