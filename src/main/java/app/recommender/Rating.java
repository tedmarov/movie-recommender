package app.recommender;

public record Rating(int userId, int movieId, double rating, long timestamp) {
    public Rating {
        if (userId <= 0 || movieId <= 0) {
            throw new IllegalArgumentException("User and movie IDs must be positive");
        }
        validateRating(rating);
    }

    static void validateRating(double rating) {
        if (!(rating >= 0.5 && rating <= 5.0) || (rating * 2) % 1 != 0) {
            throw new IllegalArgumentException("Rating must be between 0.5 and 5.0 in half-star increments");
        }
    }
}
