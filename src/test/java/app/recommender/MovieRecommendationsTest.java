package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MovieRecommendationsTest {
    @Test
    void averagesWeightedRatingsFromClosestUsersAndHandlesNoContributors() {
        Movie first = new Movie(1, "First", List.of());
        Movie second = new Movie(2, "Second", List.of());
        Movie third = new Movie(3, "Third", List.of());
        Movie fourth = new Movie(4, "Fourth", List.of());
        MovieLens data = new MovieLens(List.of(first, second, third, fourth), List.of(
                new Rating(1, 1, 2.0, 0),
                new Rating(2, 1, 3.0, 0),
                new Rating(2, 2, 4.0, 0),
                new Rating(3, 1, 1.0, 0),
                new Rating(3, 2, 2.0, 0),
                new Rating(4, 3, 5.0, 0)));

        assertEquals(List.of(
                new MovieScore(second, 24.0),
                new MovieScore(first, 18.0),
                new MovieScore(fourth, 0.0),
                new MovieScore(third, 0.0)), MovieRecommendations.rank(data, 1, 1));
        assertEquals(List.of(
                new MovieScore(second, 14.0),
                new MovieScore(first, 10.0),
                new MovieScore(fourth, 0.0),
                new MovieScore(third, 0.0)), MovieRecommendations.rank(data, 1, 10));
    }

    @Test
    void usesLatestRatingsInSimilarityAndWeightedScores() {
        Movie first = new Movie(1, "First", List.of());
        Movie second = new Movie(2, "Second", List.of());
        MovieLens data = new MovieLens(List.of(first, second), List.of(
                new Rating(1, 1, 2.0, 0),
                new Rating(2, 1, 3.0, 20),
                new Rating(2, 1, 1.0, 10),
                new Rating(2, 2, 4.0, 20),
                new Rating(2, 2, 2.0, 10)));

        assertEquals(List.of(
                new MovieScore(second, 24.0),
                new MovieScore(first, 18.0)), MovieRecommendations.rank(data, 1, 1));
    }

    @Test
    void rejectsInvalidCountsUnknownUsersAndMissingNeighbors() {
        Movie movie = new Movie(1, "Movie", List.of());
        MovieLens data = new MovieLens(List.of(movie), List.of(new Rating(1, 1, 4.0, 0)));

        assertThrows(IllegalArgumentException.class, () -> MovieRecommendations.rank(data, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> MovieRecommendations.rank(data, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> MovieRecommendations.rank(data, 2, 1));
        assertThrows(IllegalArgumentException.class, () -> MovieRecommendations.rank(data, 1, 1));
    }

    @Test
    void groupsRankedMoviesAndAppliesLimitsSeparately() {
        Movie first = new Movie(1, "First", List.of());
        Movie second = new Movie(2, "Second", List.of());
        Movie third = new Movie(3, "Third", List.of());
        Movie fourth = new Movie(4, "Fourth", List.of());
        MovieLens data = new MovieLens(List.of(first, second, third, fourth), List.of(
                new Rating(1, 1, 2.0, 0),
                new Rating(1, 3, 2.0, 0),
                new Rating(2, 1, 3.0, 0),
                new Rating(2, 2, 4.0, 0),
                new Rating(2, 3, 5.0, 0),
                new Rating(2, 4, 3.0, 0)));

        assertEquals(new MovieRecommendationGroups(
                List.of(new MovieScore(third, 80.0)),
                List.of(new MovieScore(second, 64.0))),
                MovieRecommendations.group(data, 1, 1, 1));
        assertEquals(new MovieRecommendationGroups(
                List.of(new MovieScore(third, 80.0), new MovieScore(first, 48.0)),
                List.of(new MovieScore(second, 64.0), new MovieScore(fourth, 48.0))),
                MovieRecommendations.group(data, 1, 1, 5));
    }

    @Test
    void returnsEmptyUnratedGroupAndRejectsInvalidRequests() {
        Movie movie = new Movie(1, "Movie", List.of());
        MovieLens data = new MovieLens(List.of(movie), List.of(
                new Rating(1, 1, 2.0, 0),
                new Rating(2, 1, 3.0, 0)));

        assertEquals(new MovieRecommendationGroups(
                List.of(new MovieScore(movie, 18.0)), List.of()),
                MovieRecommendations.group(data, 1, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> MovieRecommendations.group(data, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> MovieRecommendations.group(data, 2, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> MovieRecommendations.group(data, 3, 1, 1));
    }

    @Test
    void groupResultsAreDefensivelyCopied() {
        MovieScore score = new MovieScore(new Movie(1, "Movie", List.of()), 1.0);
        List<MovieScore> rated = new ArrayList<>(List.of(score));
        List<MovieScore> unrated = new ArrayList<>(List.of(score));
        MovieRecommendationGroups groups = new MovieRecommendationGroups(rated, unrated);

        rated.clear();
        unrated.clear();
        assertEquals(List.of(score), groups.rated());
        assertEquals(List.of(score), groups.unrated());
        assertThrows(UnsupportedOperationException.class, () -> groups.rated().clear());
        assertThrows(UnsupportedOperationException.class, () -> groups.unrated().clear());
    }

    @Test
    void recommendsUnseenMoviesFromPersonalRatingsWithoutChangingData() {
        Movie first = new Movie(1, "First", List.of());
        Movie second = new Movie(2, "Second", List.of());
        Movie third = new Movie(3, "Third", List.of());
        Movie unsupported = new Movie(4, "Unsupported", List.of());
        List<Rating> records = List.of(
                new Rating(1, 1, 5.0, 0), new Rating(1, 2, 4.0, 0),
                new Rating(2, 1, 1.0, 0), new Rating(2, 3, 4.0, 0));
        MovieLens data = new MovieLens(List.of(first, second, third, unsupported), records);
        Map<Integer, Double> personal = new HashMap<>(Map.of(1, 5.0));

        assertEquals(List.of(new MovieScore(second, 100.0)),
                MovieRecommendations.recommendForRatings(data, personal, 1, 5));
        assertEquals(List.of(new MovieScore(second, 100.0), new MovieScore(third, 20.0)),
                MovieRecommendations.recommendForRatings(data, personal, 2, 5));
        assertEquals(List.of(new MovieScore(second, 100.0)),
                MovieRecommendations.recommendForRatings(data, personal, 2, 1));
        assertEquals(List.of(new MovieScore(second, 10.0)),
                MovieRecommendations.recommendForRatings(data, Map.of(1, 0.5), 1, 1));
        assertEquals(Map.of(1, 5.0), personal);
        assertEquals(records, data.ratings());
    }

    @Test
    void rejectsPersonalRatingsWithoutOverlapOrWithInvalidValues() {
        Movie first = new Movie(1, "First", List.of());
        Movie unrated = new Movie(2, "Unrated", List.of());
        MovieLens data = new MovieLens(List.of(first, unrated), List.of(new Rating(1, 1, 4.0, 0)));

        IllegalArgumentException noOverlap = assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, Map.of(2, 4.0), 1, 1));
        assertTrue(noOverlap.getMessage().contains("No overlap"));
        assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, Map.of(), 1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, Map.of(3, 4.0), 1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, Map.of(1, 3.2), 1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, Map.of(1, Double.NaN), 1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, Map.of(1, 4.0), 0, 1));
        assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, Map.of(1, 4.0), 1, 0));
        assertEquals(List.of(), MovieRecommendations.recommendForRatings(data, Map.of(1, 4.0), 1, 1));

        Map<Integer, Double> nullRating = new HashMap<>();
        nullRating.put(1, null);
        assertThrows(IllegalArgumentException.class,
                () -> MovieRecommendations.recommendForRatings(data, nullRating, 1, 1));
    }
}
