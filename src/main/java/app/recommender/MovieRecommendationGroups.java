package app.recommender;

import java.util.List;

public record MovieRecommendationGroups(List<MovieScore> rated, List<MovieScore> unrated) {
    public MovieRecommendationGroups {
        rated = List.copyOf(rated);
        unrated = List.copyOf(unrated);
    }
}
