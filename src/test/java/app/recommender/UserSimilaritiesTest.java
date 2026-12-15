package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class UserSimilaritiesTest {
    @Test
    void usesLatestRatingsAndSortsByScoreThenUserId() {
        Movie first = new Movie(1, "First", List.of());
        Movie second = new Movie(2, "Second", List.of());
        Movie third = new Movie(3, "Third", List.of());
        MovieLens data = new MovieLens(List.of(first, second, third), List.of(
                new Rating(3, 1, 4.0, 20),
                new Rating(3, 1, 1.0, 10),
                new Rating(3, 2, 2.0, 10),
                new Rating(2, 1, 3.0, 10),
                new Rating(2, 2, 5.0, 20),
                new Rating(2, 2, 1.0, 10),
                new Rating(1, 1, 3.0, 10),
                new Rating(1, 2, 5.0, 10),
                new Rating(4, 3, 5.0, 10)));

        assertEquals(List.of(
                new UserSimilarity(1, 22.0),
                new UserSimilarity(2, 22.0),
                new UserSimilarity(4, 0.0)), UserSimilarities.calculate(data, 3));
    }

    @Test
    void returnsNoOtherUsersForASingleUser() {
        Movie movie = new Movie(1, "Movie", List.of());
        MovieLens data = new MovieLens(List.of(movie), List.of(new Rating(1, 1, 4.0, 0)));

        assertEquals(List.of(), UserSimilarities.calculate(data, 1));
    }

    @Test
    void rejectsUnknownUserAndConflictingLatestRatings() {
        Movie movie = new Movie(1, "Movie", List.of());
        MovieLens data = new MovieLens(List.of(movie), List.of(new Rating(1, 1, 4.0, 0)));
        MovieLens conflict = new MovieLens(List.of(movie), List.of(
                new Rating(1, 1, 3.0, 10), new Rating(1, 1, 4.0, 10)));

        assertThrows(IllegalArgumentException.class, () -> UserSimilarities.calculate(data, 2));
        assertThrows(IllegalArgumentException.class, () -> UserSimilarities.calculate(conflict, 1));
    }
}
