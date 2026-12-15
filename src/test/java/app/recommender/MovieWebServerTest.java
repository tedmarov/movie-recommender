package app.recommender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MovieWebServerTest {
    private HttpServer server;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void startServer() throws IOException {
        MovieLens data = new MovieLens(
                List.of(new Movie(1, "First", List.of()), new Movie(2, "A <script>", List.of())),
                List.of(new Rating(1, 1, 2.0, 0), new Rating(4, 1, 3.0, 0),
                        new Rating(4, 2, 4.0, 0), new Rating(8, 1, 1.5, 0),
                        new Rating(8, 2, 1.5, 0)));
        server = MovieWebServer.start(data, 0);
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void displaysFormAndEscapedRecommendationResults() throws IOException, InterruptedException {
        HttpResponse<String> form = get("/");
        assertEquals(200, form.statusCode());
        assertTrue(form.body().contains("Show recommendations"));
        assertTrue(form.body().contains("Choose a viewer above"));

        HttpResponse<String> results = get("/?user=1&neighbors=1&limit=1");
        assertEquals(200, results.statusCode());
        assertTrue(results.body().contains("First</span>"));
        assertTrue(results.body().contains("A &lt;script&gt;</span>"));
        assertTrue(results.body().contains("Score</span><strong>18.0</strong>"));
        assertTrue(results.body().contains("Score</span><strong>24.0</strong>"));
        assertFalse(results.body().contains("A <script>"));
    }

    @Test
    void roundsScoresForDisplay() throws IOException, InterruptedException {
        HttpResponse<String> results = get("/?user=1&neighbors=2&limit=1");
        assertEquals(200, results.statusCode());
        assertTrue(results.body().contains("Score</span><strong>11.3</strong>"));
        assertTrue(results.body().contains("Score</span><strong>14.3</strong>"));
    }

    @Test
    void sampleViewersComeFromDataAndUseCurrentSettings() throws IOException, InterruptedException {
        HttpResponse<String> form = get("/");
        assertTrue(form.body().contains("Advanced options"));
        assertTrue(form.body().contains("value=\"4\" formnovalidate>Viewer 4"));
        assertTrue(form.body().contains("value=\"8\" formnovalidate>Viewer 8"));
        assertFalse(form.body().contains("formnovalidate>Viewer 2"));

        HttpResponse<String> result = get("/?user=1&neighbors=2&limit=1&sample=4");
        assertEquals(200, result.statusCode());
        assertTrue(result.body().contains("name=\"user\" type=\"number\" min=\"1\" required value=\"4\""));
        assertTrue(result.body().contains("name=\"neighbors\" type=\"number\" min=\"1\" required value=\"2\""));
        assertTrue(result.body().contains("name=\"limit\" type=\"number\" min=\"1\" required value=\"1\""));
    }

    @Test
    void reportsInvalidRequestsAndUnknownUsers() throws IOException, InterruptedException {
        assertEquals(400, get("/?user=0&neighbors=1&limit=1").statusCode());
        HttpResponse<String> unknown = get("/?user=9&neighbors=1&limit=1");
        assertEquals(400, unknown.statusCode());
        assertTrue(unknown.body().contains("User ID not found. Try a sample viewer."));
        assertEquals(400, get("/?user=1&user=2&neighbors=1&limit=1").statusCode());
        assertEquals(404, get("/missing").statusCode());
    }

    @Test
    void recommendsFromPersonalRatingsWithoutSavingThem() throws IOException, InterruptedException {
        assertTrue(get("/").body().contains("href=\"/personal\""));
        HttpResponse<String> form = get("/personal");
        assertEquals(200, form.statusCode());
        assertTrue(form.body().contains("A &lt;script&gt;"));
        assertFalse(form.body().contains("A <script>"));

        HttpResponse<String> results = post("/personal", "movie_1=2.0&movie_2=");
        assertEquals(200, results.statusCode());
        assertEquals("no-store", results.headers().firstValue("Cache-Control").orElseThrow());
        assertEquals(null, results.uri().getRawQuery());
        assertTrue(results.body().contains("<option value=\"2.0\" selected>2.0</option>"));
        String recommendations = results.body().substring(
                results.body().indexOf("<h3>Recommended movies</h3>"),
                results.body().indexOf("<h2 id=\"rating-title\">"));
        assertTrue(recommendations.contains("A &lt;script&gt;"));
        assertFalse(recommendations.contains("First</span>"));
        assertTrue(recommendations.contains("14.3</strong>"));
        assertFalse(get("/personal").body().contains(" selected>"));
    }

    @Test
    void personalRatingsRejectInvalidForms() throws IOException, InterruptedException {
        HttpResponse<String> empty = post("/personal", "movie_1=&movie_2=");
        assertEquals(400, empty.statusCode());
        assertTrue(empty.body().contains("At least one movie rating is required"));
        assertTrue(empty.body().indexOf("At least one movie rating is required")
                < empty.body().indexOf("<h2 id=\"rating-title\">"));

        assertEquals(400, post("/personal", "movie_1=1.2").statusCode());
        assertEquals(400, post("/personal", "movie_1=NaN").statusCode());
        assertEquals(400, post("/personal", "movie_999=3.0").statusCode());
        assertEquals(400, post("/personal", "movie_1=2.0&movie_1=3.0").statusCode());
        assertEquals(400, post("/personal", "movie_1=%").statusCode());
        assertEquals(413, post("/personal", "x".repeat(8193)).statusCode());
    }

    @Test
    void offersTheTwentyMostRatedMovies() throws IOException, InterruptedException {
        List<Movie> movies = new ArrayList<>();
        List<Rating> ratings = new ArrayList<>();
        for (int id = 1; id <= 22; id++) {
            movies.add(new Movie(id, Character.toString('A' + id - 1), List.of()));
            ratings.add(new Rating(1, id, 3.0, 0));
        }
        ratings.add(new Rating(2, 22, 4.0, 0));
        server.stop(0);
        server = MovieWebServer.start(new MovieLens(movies, ratings), 0);

        String body = get("/personal").body();
        assertTrue(body.indexOf("name=\"movie_22\"") < body.indexOf("name=\"movie_1\""));
        assertTrue(body.contains("name=\"movie_19\""));
        assertFalse(body.contains("name=\"movie_20\""));
        assertFalse(body.contains("name=\"movie_21\""));
        assertEquals(400, post("/personal", "movie_20=3.0").statusCode());
    }

    @Test
    void personalPageExplainsWhenNoRatedMoviesExist() throws IOException, InterruptedException {
        server.stop(0);
        server = MovieWebServer.start(new MovieLens(List.of(), List.of()), 0);
        HttpResponse<String> response = get("/personal");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("No rated movies are available."));
        assertFalse(response.body().contains("Find my movies"));
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
        return client.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
