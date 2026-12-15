package app.recommender;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length != 5) {
            err.println("Usage: <movies.csv> <ratings.csv> <user-id> <neighbors> <limit>");
            return 2;
        }
        try {
            int userId = positiveInteger(args[2], "User ID");
            int neighbors = positiveInteger(args[3], "Neighbor count");
            int limit = positiveInteger(args[4], "Result limit");
            MovieLens data = MovieLensCsv.read(Path.of(args[0]), Path.of(args[1]));
            MovieRecommendationGroups groups = MovieRecommendations.group(data, userId, neighbors, limit);
            out.println("Weighted scores:");
            printGroup(out, "Rated", groups.rated());
            printGroup(out, "Unrated", groups.unrated());
            return 0;
        } catch (IOException | IllegalArgumentException e) {
            err.println("Error: " + e.getMessage());
            return 1;
        }
    }

    private static int positiveInteger(String value, String name) {
        try {
            int number = Integer.parseInt(value);
            if (number > 0) {
                return number;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a positive integer", e);
        }
        throw new IllegalArgumentException(name + " must be a positive integer");
    }

    private static void printGroup(PrintStream out, String name, List<MovieScore> scores) {
        out.println(name + ":");
        if (scores.isEmpty()) {
            out.println("(none)");
        }
        for (MovieScore score : scores) {
            out.println(score.movie().title() + " (" + score.movie().id() + "): " + score.score());
        }
    }
}
