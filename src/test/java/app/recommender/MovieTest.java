package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MovieTest {
    @Test
    void rejectsNonpositiveIdsAndBlankTitles() {
        assertThrows(IllegalArgumentException.class, () -> new Movie(0, "Movie", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Movie(-1, "Movie", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Movie(1, "  ", List.of()));
        assertThrows(NullPointerException.class, () -> new Movie(1, null, List.of()));
    }

    @Test
    void rejectsNullGenresAndGenreElements() {
        assertThrows(NullPointerException.class, () -> new Movie(1, "Movie", null));
        List<String> genres = new ArrayList<>();
        genres.add(null);
        assertThrows(NullPointerException.class, () -> new Movie(1, "Movie", genres));
    }

    @Test
    void preservesGenreOrderAndDefensivelyCopiesGenres() {
        List<String> genres = new ArrayList<>(List.of("Drama", "Comedy"));
        Movie movie = new Movie(1, "Movie", genres);
        genres.clear();

        assertEquals(1, movie.id());
        assertEquals("Movie", movie.title());
        assertEquals(List.of("Drama", "Comedy"), movie.genres());
        assertThrows(UnsupportedOperationException.class, () -> movie.genres().add("Action"));
    }
}
