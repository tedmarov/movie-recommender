package app.recommender;

import java.util.List;

public record MovieLens(List<Movie> movies, List<Rating> ratings) {
    public MovieLens {
        movies = List.copyOf(movies);
        ratings = List.copyOf(ratings);
    }
}
