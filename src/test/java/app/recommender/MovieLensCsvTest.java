package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MovieLensCsvTest {
    @TempDir
    Path directory;

    @Test
    void readsQuotedUtf8MoviesAndRatings() throws IOException {
        Path movies = write("movies.csv", "movieId,title,genres\n"
                + "1,\"Am\u00e9lie, \"\"A Story\"\" (2001)\",Comedy|Romance\n"
                + "2,\"A title\non two lines\",Drama\n");
        Path ratings = write("ratings.csv", "userId,movieId,rating,timestamp\n"
                + "7,1,4.5,1537799250\n");

        MovieLens data = MovieLensCsv.read(movies, ratings);

        assertEquals(List.of(
                new Movie(1, "Am\u00e9lie, \"A Story\" (2001)", List.of("Comedy", "Romance")),
                new Movie(2, "A title\non two lines", List.of("Drama"))), data.movies());
        assertEquals(List.of(new Rating(7, 1, 4.5, 1537799250L)), data.ratings());
    }

    @Test
    void mapsMissingGenreSentinelAndEmptyFieldToEmptyLists() throws IOException {
        Path movies = write("movies.csv", "movieId,title,genres\n"
                + "1,First,(no genres listed)\n"
                + "2,Second,\n");

        assertEquals(List.of(
                new Movie(1, "First", List.of()),
                new Movie(2, "Second", List.of())), MovieLensCsv.readMovies(movies));
    }

    @Test
    void reportsBadHeaderAndWrongFieldCountWithRecordLocation() throws IOException {
        Path badHeader = write("header.csv", "id,title,genres\n");
        IOException headerError = assertThrows(IOException.class, () -> MovieLensCsv.readMovies(badHeader));
        assertTrue(headerError.getMessage().contains(badHeader.toString()));
        assertTrue(headerError.getMessage().contains("record 1"));

        Path badRow = write("row.csv", "movieId,title,genres\n1,Title\n");
        IOException rowError = assertThrows(IOException.class, () -> MovieLensCsv.readMovies(badRow));
        assertTrue(rowError.getMessage().contains(badRow.toString()));
        assertTrue(rowError.getMessage().contains("record 2"));
    }

    @Test
    void reportsInvalidValuesWithRecordLocation() throws IOException {
        Path ratings = write("ratings.csv", "userId,movieId,rating,timestamp\n"
                + "1,2,4.0,123\n"
                + "1,2,4.2,123\n");
        IOException error = assertThrows(IOException.class, () -> MovieLensCsv.readRatings(ratings));
        assertTrue(error.getMessage().contains(ratings.toString()));
        assertTrue(error.getMessage().contains("record 3"));

        Path badNumber = write("number.csv", "userId,movieId,rating,timestamp\nx,2,4.0,123\n");
        IOException numberError = assertThrows(IOException.class, () -> MovieLensCsv.readRatings(badNumber));
        assertTrue(numberError.getMessage().contains("record 2"));
    }

    @Test
    void reportsMalformedQuotingWithFileAndLine() throws IOException {
        Path movies = write("movies.csv", "movieId,title,genres\n1,\"Unclosed,Drama\n");

        IOException error = assertThrows(IOException.class, () -> MovieLensCsv.readMovies(movies));
        assertTrue(error.getMessage().contains(movies.toString()));
        assertTrue(error.getMessage().contains("line "));
    }

    private Path write(String name, String content) throws IOException {
        return Files.writeString(directory.resolve(name), content, StandardCharsets.UTF_8);
    }
}
