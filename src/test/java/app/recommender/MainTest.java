package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {
    @TempDir
    Path directory;

    @Test
    void loadsFilesAndPrintsRankedGroups() throws IOException {
        Path movies = Files.writeString(directory.resolve("movie data.csv"),
                "movieId,title,genres\n1,First,Drama\n2,Second,Comedy\n", StandardCharsets.UTF_8);
        Path ratings = Files.writeString(directory.resolve("ratings.csv"),
                "userId,movieId,rating,timestamp\n1,1,2.0,0\n2,1,3.0,0\n2,2,4.0,0\n",
                StandardCharsets.UTF_8);

        Result result = run(movies.toString(), ratings.toString(), "1", "1", "1");

        assertEquals(0, result.status());
        assertEquals("Weighted scores:\nRated:\nFirst (1): 18.0\nUnrated:\nSecond (2): 24.0\n",
                result.out().replace("\r\n", "\n"));
        assertEquals("", result.err());
    }

    @Test
    void reportsInvalidArgumentsAndMissingFiles() {
        Result usage = run();
        assertEquals(2, usage.status());
        assertTrue(usage.err().startsWith("Usage:"));

        Result number = run("movies.csv", "ratings.csv", "invalid", "1", "1");
        assertEquals(1, number.status());
        assertEquals("Error: User ID must be a positive integer\n", number.err().replace("\r\n", "\n"));

        Result missing = run(directory.resolve("missing.csv").toString(), "ratings.csv", "1", "1", "1");
        assertEquals(1, missing.status());
        assertTrue(missing.err().startsWith("Error:"));
        assertEquals("", missing.out());
    }

    private Result run(String... args) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);
                PrintStream err = new PrintStream(error, true, StandardCharsets.UTF_8)) {
            int status = Main.run(args, out, err);
            return new Result(status, output.toString(StandardCharsets.UTF_8),
                    error.toString(StandardCharsets.UTF_8));
        }
    }

    private record Result(int status, String out, String err) {
    }
}
