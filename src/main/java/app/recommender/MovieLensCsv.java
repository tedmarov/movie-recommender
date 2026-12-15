package app.recommender;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

public final class MovieLensCsv {
    private static final List<String> MOVIE_HEADER = List.of("movieId", "title", "genres");
    private static final List<String> RATING_HEADER = List.of("userId", "movieId", "rating", "timestamp");

    private MovieLensCsv() {
    }

    public static MovieLens read(Path movies, Path ratings) throws IOException {
        return new MovieLens(readMovies(movies), readRatings(ratings));
    }

    public static List<Movie> readMovies(Path path) throws IOException {
        return readRecords(path, MOVIE_HEADER, record -> {
            String genres = record.get(2);
            List<String> genreList = genres.isEmpty() || genres.equals("(no genres listed)")
                    ? List.of()
                    : List.of(genres.split("\\|", -1));
            return new Movie(Integer.parseInt(record.get(0)), record.get(1), genreList);
        });
    }

    public static List<Rating> readRatings(Path path) throws IOException {
        return readRecords(path, RATING_HEADER, record -> new Rating(
                Integer.parseInt(record.get(0)),
                Integer.parseInt(record.get(1)),
                Double.parseDouble(record.get(2)),
                Long.parseLong(record.get(3))));
    }

    private static <T> List<T> readRecords(
            Path path, List<String> expectedHeader, Function<CSVRecord, T> convert) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
                CSVParser parser = CSVFormat.RFC4180.parse(reader)) {
            try {
                Iterator<CSVRecord> records = parser.iterator();
                if (!records.hasNext() || !records.next().toList().equals(expectedHeader)) {
                    throw new IOException(path + ": record 1: expected header " + expectedHeader);
                }

                List<T> result = new ArrayList<>();
                while (records.hasNext()) {
                    CSVRecord record = records.next();
                    if (record.size() != expectedHeader.size()) {
                        throw new IOException(path + ": record " + record.getRecordNumber()
                                + ": expected " + expectedHeader.size() + " fields, found " + record.size());
                    }
                    try {
                        result.add(convert.apply(record));
                    } catch (IllegalArgumentException e) {
                        throw new IOException(path + ": record " + record.getRecordNumber()
                                + ": " + e.getMessage(), e);
                    }
                }
                return List.copyOf(result);
            } catch (UncheckedIOException e) {
                throw new IOException(path + ": line " + parser.getCurrentLineNumber()
                        + ": " + e.getCause().getMessage(), e.getCause());
            }
        }
    }
}
