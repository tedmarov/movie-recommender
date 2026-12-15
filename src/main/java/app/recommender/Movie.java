package app.recommender;

import java.util.List;
import java.util.Objects;

public record Movie(int id, String title, List<String> genres) {
    public Movie {
        if (id <= 0) {
            throw new IllegalArgumentException("Movie ID must be positive");
        }
        Objects.requireNonNull(title, "title");
        if (title.isBlank()) {
            throw new IllegalArgumentException("Movie title must not be blank");
        }
        genres = List.copyOf(genres);
    }
}
