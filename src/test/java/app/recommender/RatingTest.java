package app.recommender;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class RatingTest {
    @Test
    void acceptsBoundaryRatings() {
        assertDoesNotThrow(() -> new Rating(1, 2, 0.5, 123L));
        assertDoesNotThrow(() -> new Rating(1, 2, 5.0, 123L));
    }

    @Test
    void rejectsInvalidIdsAndRatings() {
        assertThrows(IllegalArgumentException.class, () -> new Rating(0, 1, 3.0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Rating(1, -1, 3.0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Rating(1, 1, 0.0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Rating(1, 1, 5.5, 0));
        assertThrows(IllegalArgumentException.class, () -> new Rating(1, 1, 3.2, 0));
        assertThrows(IllegalArgumentException.class, () -> new Rating(1, 1, Double.NaN, 0));
    }
}
