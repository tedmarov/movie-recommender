package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MovieRankerTest {
    @Test
    void ranksAveragesAndIncludesUnratedMoviesByDefault() {
        Movie unrated = new Movie(1, "Unrated", List.of());
        Movie first = new Movie(2, "First", List.of());
        Movie second = new Movie(3, "Second", List.of());
        MovieLens data = new MovieLens(List.of(unrated, first, second), List.of(
                new Rating(1, 2, 4.5, 0),
                new Rating(2, 2, 3.0, 0),
                new Rating(1, 3, 4.0, 0)));

        assertEquals(List.of(
                new MovieRanking(second, 4.0, 1),
                new MovieRanking(first, 3.75, 2),
                new MovieRanking(unrated, 0.0, 0)), MovieRanker.rank(data));
    }

    @Test
    void minimumRatingCountIsInclusive() {
        Movie none = new Movie(1, "None", List.of());
        Movie one = new Movie(2, "One", List.of());
        Movie two = new Movie(3, "Two", List.of());
        MovieLens data = new MovieLens(List.of(none, one, two), List.of(
                new Rating(1, 2, 5.0, 0),
                new Rating(1, 3, 3.0, 0),
                new Rating(2, 3, 4.0, 0)));

        assertEquals(List.of(new MovieRanking(two, 3.5, 2)), MovieRanker.rank(data, 2));
        assertEquals(List.of(
                new MovieRanking(one, 5.0, 1),
                new MovieRanking(two, 3.5, 2)), MovieRanker.rank(data, 1));
        assertTrue(MovieRanker.rank(data, 3).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> MovieRanker.rank(data, -1));
    }

    @Test
    void breaksAverageTiesByTitleThenIdNotRatingCount() {
        Movie zulu = new Movie(1, "Zulu", List.of());
        Movie alphaLaterId = new Movie(3, "Alpha", List.of());
        Movie alphaEarlierId = new Movie(2, "Alpha", List.of());
        MovieLens data = new MovieLens(List.of(zulu, alphaLaterId, alphaEarlierId), List.of(
                new Rating(1, 1, 4.0, 0),
                new Rating(2, 1, 4.0, 0),
                new Rating(1, 3, 4.0, 0),
                new Rating(1, 2, 4.0, 0)));

        assertEquals(List.of(
                new MovieRanking(alphaEarlierId, 4.0, 1),
                new MovieRanking(alphaLaterId, 4.0, 1),
                new MovieRanking(zulu, 4.0, 2)), MovieRanker.rank(data));
    }

    @Test
    void rejectsUnknownAndDuplicateMovieIds() {
        Movie movie = new Movie(1, "Movie", List.of());
        MovieLens unknown = new MovieLens(List.of(movie), List.of(new Rating(1, 2, 4.0, 0)));
        MovieLens duplicate = new MovieLens(
                List.of(movie, new Movie(1, "Other", List.of())), List.of());

        assertThrows(IllegalArgumentException.class, () -> MovieRanker.rank(unknown));
        assertThrows(IllegalArgumentException.class, () -> MovieRanker.rank(duplicate));
    }

    @Test
    void usesOnlyTheLatestRatingPerUserAndMovie() {
        Movie movie = new Movie(1, "Movie", List.of());
        MovieLens data = new MovieLens(List.of(movie), List.of(
                new Rating(1, 1, 5.0, 30),
                new Rating(2, 1, 3.0, 20),
                new Rating(1, 1, 1.0, 10),
                new Rating(1, 1, 5.0, 30)));

        assertEquals(List.of(new MovieRanking(movie, 4.0, 2)), MovieRanker.rank(data, 2));
        assertTrue(MovieRanker.rank(data, 3).isEmpty());
    }

    @Test
    void rejectsConflictsOnlyAtTheLatestTimestamp() {
        Movie movie = new Movie(1, "Movie", List.of());
        MovieLens conflict = new MovieLens(List.of(movie), List.of(
                new Rating(1, 1, 3.0, 20), new Rating(1, 1, 4.0, 20)));
        MovieLens superseded = new MovieLens(List.of(movie), List.of(
                new Rating(1, 1, 3.0, 10),
                new Rating(1, 1, 4.0, 10),
                new Rating(1, 1, 5.0, 20)));

        assertThrows(IllegalArgumentException.class, () -> MovieRanker.rank(conflict));
        assertEquals(List.of(new MovieRanking(movie, 5.0, 1)), MovieRanker.rank(superseded));
    }
}
