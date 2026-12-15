package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MovieLensTest {
    @Test
    void defensivelyCopiesBothCollections() {
        Movie movie = new Movie(1, "Movie", List.of());
        Rating rating = new Rating(1, 1, 4.0, 0);
        List<Movie> movies = new ArrayList<>(List.of(movie));
        List<Rating> ratings = new ArrayList<>(List.of(rating));
        MovieLens data = new MovieLens(movies, ratings);

        movies.clear();
        ratings.clear();

        assertEquals(List.of(movie), data.movies());
        assertEquals(List.of(rating), data.ratings());
        assertThrows(UnsupportedOperationException.class, () -> data.movies().clear());
        assertThrows(UnsupportedOperationException.class, () -> data.ratings().clear());
    }
}
