package app.recommender;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class MovieWebServer {
    private MovieWebServer() {
    }

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage: <movies.csv> <ratings.csv>");
            System.exit(2);
            return;
        }
        try {
            MovieLens data = MovieLensCsv.read(Path.of(args[0]), Path.of(args[1]));
            start(data, 8080);
            System.out.println("Movie Recommender: http://127.0.0.1:8080/");
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    static HttpServer start(MovieLens data, int port) throws IOException {
        Set<Integer> users = data.ratings().stream()
                .map(Rating::userId)
                .collect(Collectors.toUnmodifiableSet());
        List<Integer> samples = users.stream().sorted().limit(3).toList();
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 0);
        server.createContext("/", exchange -> handle(exchange, data, users, samples));
        server.start();
        return server;
    }

    private static void handle(HttpExchange exchange, MovieLens data, Set<Integer> users,
            List<Integer> samples) throws IOException {
        try (exchange) {
            if (exchange.getRequestURI().getPath().equals("/personal")) {
                handlePersonal(exchange, data);
                return;
            }
            if (!exchange.getRequestURI().getPath().equals("/")) {
                respond(exchange, 404, "Not found");
                return;
            }
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.getResponseHeaders().set("Allow", "GET");
                respond(exchange, 405, "Method not allowed");
                return;
            }

            int userId = samples.isEmpty() ? 1 : samples.get(0);
            int neighbors = 5;
            int limit = 5;
            int status = 200;
            String error = null;
            MovieRecommendationGroups groups = null;
            String query = exchange.getRequestURI().getRawQuery();
            if (query != null) {
                try {
                    Map<String, String> parameters = parseQuery(query);
                    if (!parameters.keySet().containsAll(Set.of("user", "neighbors", "limit"))
                            || !Set.of("user", "neighbors", "limit", "sample").containsAll(parameters.keySet())) {
                        throw new IllegalArgumentException("Enter a user ID, neighbor count, and result limit.");
                    }
                    userId = positiveInteger(parameters.getOrDefault("sample", parameters.get("user")), "User ID");
                    neighbors = positiveInteger(parameters.get("neighbors"), "Neighbor count");
                    limit = positiveInteger(parameters.get("limit"), "Result limit");
                    if (!users.contains(userId)) {
                        throw new IllegalArgumentException(users.isEmpty()
                                ? "No viewer ratings are available."
                                : "User ID not found. Try a sample viewer.");
                    }
                    groups = MovieRecommendations.group(data, userId, neighbors, limit);
                } catch (IllegalArgumentException e) {
                    status = 400;
                    error = e.getMessage();
                }
            }
            respond(exchange, status, page(userId, neighbors, limit, error, groups, samples));
        }
    }

    private static void handlePersonal(HttpExchange exchange, MovieLens data) throws IOException {
        String method = exchange.getRequestMethod();
        if (!method.equals("GET") && !method.equals("POST")) {
            exchange.getResponseHeaders().set("Allow", "GET, POST");
            respond(exchange, 405, "Method not allowed");
            return;
        }

        List<Movie> movies;
        try {
            movies = MovieRanker.rank(data, 1).stream()
                    .sorted(Comparator.comparingInt(MovieRanking::ratingCount).reversed()
                            .thenComparing(ranking -> ranking.movie().title())
                            .thenComparingInt(ranking -> ranking.movie().id()))
                    .limit(20)
                    .map(MovieRanking::movie)
                    .toList();
        } catch (IllegalArgumentException e) {
            respond(exchange, 500, "Invalid MovieLens data: " + escape(e.getMessage()));
            return;
        }

        Map<Integer, Double> ratings = new HashMap<>();
        List<MovieScore> scores = null;
        String error = null;
        int status = 200;
        if (method.equals("POST")) {
            String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
            if (contentType == null
                    || !contentType.split(";", 2)[0].trim().equalsIgnoreCase("application/x-www-form-urlencoded")) {
                respond(exchange, 415, "Expected form data");
                return;
            }
            byte[] body;
            try (InputStream input = exchange.getRequestBody()) {
                body = input.readNBytes(8193);
            }
            if (body.length > 8192) {
                respond(exchange, 413, "Form data is too large");
                return;
            }
            try {
                readPersonalRatings(new String(body, StandardCharsets.UTF_8), movies, ratings);
                scores = MovieRecommendations.recommendForRatings(data, ratings, 5, 5);
            } catch (IllegalArgumentException e) {
                status = 400;
                error = e.getMessage();
            }
        }
        respond(exchange, status, personalPage(movies, ratings, error, scores));
    }

    private static void readPersonalRatings(String body, List<Movie> movies, Map<Integer, Double> ratings) {
        Set<Integer> allowedIds = movies.stream().map(Movie::id).collect(Collectors.toUnmodifiableSet());
        Map<String, String> parameters = body.isEmpty() ? Map.of() : parseQuery(body);
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            if (!entry.getKey().startsWith("movie_")) {
                throw new IllegalArgumentException("Invalid movie selection.");
            }
            int movieId = positiveInteger(entry.getKey().substring(6), "Movie ID");
            if (!allowedIds.contains(movieId)) {
                throw new IllegalArgumentException("Invalid movie selection.");
            }
            if (!entry.getValue().isEmpty()) {
                double rating;
                try {
                    rating = Double.parseDouble(entry.getValue());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Choose a valid rating.", e);
                }
                Rating.validateRating(rating);
                ratings.put(movieId, rating);
            }
        }
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> parameters = new HashMap<>();
        for (String part : query.split("&", -1)) {
            String[] pair = part.split("=", 2);
            String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
            String value = URLDecoder.decode(pair.length == 2 ? pair[1] : "", StandardCharsets.UTF_8);
            if (parameters.putIfAbsent(key, value) != null) {
                throw new IllegalArgumentException("Duplicate form field.");
            }
        }
        return parameters;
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

    private static StringBuilder pageStart() {
        return new StringBuilder("""
                <!doctype html>
                <html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Movie Recommender</title>
                <style>
                * { box-sizing: border-box; }
                body { margin: 0; background: #f7f5f1; color: #242323; font-family: system-ui, sans-serif; }
                .topbar { background: #fff; border-bottom: 1px solid #e8e3dc; }
                .topbar-inner { max-width: 1120px; margin: auto; padding: 1rem 2rem;
                    display: flex; align-items: center; justify-content: space-between; gap: 1rem; }
                .brand { display: flex; align-items: center; gap: .75rem; font-weight: 750; }
                .brand-mark { display: grid; place-items: center; width: 2.5rem; height: 2.5rem;
                    border-radius: .75rem; background: #8d4034; color: white; font-family: Georgia, serif; }
                .brand small { display: block; color: #706963; font-size: .72rem; font-weight: 500; }
                .local-label { color: #706963; font-size: .78rem; }
                main { max-width: 1120px; margin: auto; padding: 3.5rem 2rem 5rem; }
                .eyebrow { color: #8d4034; font-size: .72rem; font-weight: 750;
                    letter-spacing: .12em; text-transform: uppercase; }
                h1, h2, h3, p { margin-top: 0; }
                h1 { max-width: 680px; margin-bottom: .8rem; font-family: Georgia, serif;
                    font-size: clamp(2.4rem, 5vw, 3.8rem); line-height: 1.08; letter-spacing: -.035em; }
                .intro { max-width: 620px; color: #655f5a; line-height: 1.6; }
                .panel { background: #fff; border: 1px solid #e8e3dc; border-radius: 1rem;
                    box-shadow: 0 8px 26px rgba(45, 37, 29, .04); }
                .search-panel { margin-top: 2rem; padding: 1.5rem; }
                .panel-heading { margin-bottom: 1.25rem; }
                .panel-heading h2 { margin-bottom: .35rem; font-size: 1.15rem; }
                .muted { color: #655f5a; line-height: 1.5; }
                .panel-heading p { margin-bottom: 0; font-size: .9rem; }
                .form-main { display: grid; grid-template-columns: minmax(0, 1fr) auto;
                    align-items: end; gap: 1rem; }
                label { display: grid; gap: .45rem; font-size: .84rem; font-weight: 650; }
                input, select { width: 100%; min-width: 0; padding: .8rem; border: 1px solid #cbc4bd;
                    border-radius: .55rem; background: #fff; color: #242323; font: inherit; }
                input:focus-visible, select:focus-visible, button:focus-visible, a:focus-visible {
                    outline: 3px solid #bd7d6e; outline-offset: 2px; }
                button { min-height: 2.9rem; padding: .75rem 1.15rem; border: 0; border-radius: .55rem;
                    background: #8d4034; color: white; font: inherit; font-weight: 700; cursor: pointer; }
                button:hover { background: #713125; }
                .page-link { display: inline-block; color: #713125; font-weight: 650; }
                .rating-list { display: grid; gap: .75rem; margin: 1.25rem 0; }
                .rating-row { display: grid; grid-template-columns: minmax(0, 1fr) 8rem;
                    align-items: center; gap: 1rem; padding-bottom: .75rem; border-bottom: 1px solid #f0ece7; }
                .rating-row span { overflow-wrap: anywhere; }
                .samples { display: flex; flex-wrap: wrap; align-items: center; gap: .5rem;
                    margin-top: 1rem; }
                .samples span { color: #655f5a; font-size: .84rem; }
                .sample-button { min-height: 0; padding: .35rem .7rem; border: 1px solid #e0d6cf;
                    background: #faf8f5; color: #713125; font-size: .8rem; }
                .sample-button:hover { background: #f0e9e3; }
                .advanced { margin-top: 1.25rem; padding-top: 1rem; border-top: 1px solid #f0ece7; }
                summary { color: #655f5a; font-size: .85rem; font-weight: 650; cursor: pointer; }
                summary:focus-visible { outline: 3px solid #bd7d6e; outline-offset: 3px; }
                .advanced-fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr));
                    gap: 1rem; margin-top: 1rem; }
                .error { margin: 1rem 0 0; color: #a12626; font-weight: 600; }
                .empty { margin-top: 1.5rem; padding: 2.5rem 1.5rem; text-align: center;
                    border: 1px dashed #d8cfc6; border-radius: 1rem; }
                .empty h2 { margin-bottom: .5rem; font-family: Georgia, serif; font-size: 1.5rem; }
                .empty p:last-child { margin-bottom: 0; }
                .results-heading { margin: 2.5rem 0 1rem; }
                .results-heading h2 { margin-bottom: .35rem; font-family: Georgia, serif; font-size: 1.8rem; }
                .results-heading p { margin-bottom: 0; font-size: .9rem; }
                .results-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 1rem; }
                .result-panel { padding: 1.4rem; }
                .result-panel h3 { margin-bottom: .3rem; font-size: 1.05rem; }
                .result-panel > p { margin-bottom: 1rem; font-size: .85rem; }
                ol { list-style: none; padding: 0; margin: 0; }
                li { display: flex; align-items: center; gap: .8rem; padding: .9rem 0;
                    border-top: 1px solid #f0ece7; }
                .movie-info { min-width: 0; flex: 1; }
                .movie-title { display: block; font-size: .94rem; font-weight: 650; overflow-wrap: anywhere; }
                .movie-id { display: block; margin-top: .2rem; color: #706963; font-size: .75rem; }
                .score { flex-shrink: 0; text-align: right; }
                .score-label { display: block; color: #706963; font-size: .7rem; }
                .score strong { color: #8d4034; font-size: .85rem; }
                @media (max-width: 700px) {
                    .topbar-inner { padding: 1rem; }
                    main { padding: 2.5rem 1rem 3rem; }
                    .results-grid { grid-template-columns: 1fr; }
                }
                @media (max-width: 420px) {
                    .local-label { display: none; }
                    .form-main, .advanced-fields { grid-template-columns: 1fr; }
                    .rating-row { grid-template-columns: minmax(0, 1fr) 7rem; }
                }
                </style></head><body>
                <header class="topbar"><div class="topbar-inner">
                <div class="brand"><span class="brand-mark" aria-hidden="true">M</span>
                <span>Movie Recommender<small>Using MovieLens data</small></span></div>
                <span class="local-label">Local demo</span></div></header>
                <main>
                """);
    }

    private static String page(int userId, int neighbors, int limit, String error,
            MovieRecommendationGroups groups, List<Integer> samples) {
        StringBuilder html = pageStart();
        html.append("""
                <p class="eyebrow">A little inspiration for movie night</p>
                <h1>Find something worth watching.</h1>
                <p class="intro">Explore movie suggestions based on the ratings of similar MovieLens users.</p>
                <a class="page-link" href="/personal">Rate movies yourself</a>
                <section class="panel search-panel" aria-labelledby="search-title">
                <div class="panel-heading"><h2 id="search-title">Choose a viewer</h2>
                <p class="muted">Enter a MovieLens user ID to explore their recommendations.</p></div>
                <form method="get" action="/"><div class="form-main">
                """);
        field(html, "user", "MovieLens user ID", userId);
        html.append("<button type=\"submit\">Show recommendations</button></div>");
        if (!samples.isEmpty()) {
            html.append("<div class=\"samples\"><span>Try a sample viewer:</span>");
            for (int sample : samples) {
                html.append("<button type=\"submit\" class=\"sample-button\" name=\"sample\" value=\"")
                        .append(sample).append("\" formnovalidate>Viewer ").append(sample).append("</button>");
            }
            html.append("</div>");
        }
        html.append("<details class=\"advanced\"");
        if (error != null) {
            html.append(" open");
        }
        html.append("><summary>Advanced options</summary><div class=\"advanced-fields\">");
        field(html, "neighbors", "Similar viewers", neighbors);
        field(html, "limit", "Movies per list", limit);
        html.append("</div></details></form>");
        if (error != null) {
            html.append("<p class=\"error\" role=\"alert\">").append(escape(error)).append("</p>");
        }
        html.append("</section>");
        if (groups != null) {
            html.append("""
                    <div class="results-heading"><h2>Movie picks</h2>
                    <p class="muted">Scores show relative ranking, not 0-5 ratings.</p></div>
                    <div class="results-grid">
                    """);
            group(html, "Recommended movies", "Movies this viewer has not rated.", groups.unrated());
            group(html, "Already rated", "Movies this viewer has rated.", groups.rated());
            html.append("</div>");
        } else if (error == null) {
            html.append("""
                    <div class="empty">
                    <p class="eyebrow">Ready when you are</p>
                    <h2>Your next watch starts here.</h2>
                    <p class="muted">Choose a viewer above to see their movie picks.</p></div>
                    """);
        }
        return html.append("</main></body></html>").toString();
    }

    private static String personalPage(List<Movie> movies, Map<Integer, Double> ratings,
            String error, List<MovieScore> scores) {
        StringBuilder html = pageStart();
        html.append("""
                <p class="eyebrow">Your movie picks</p>
                <h1>Start with movies you know.</h1>
                <p class="intro">Rate at least one movie to get recommendations.
                Ratings are used for this request and are not saved by the server.</p>
                <a class="page-link" href="/">Explore sample viewers</a>
                """);
        if (error != null) {
            html.append("<p class=\"error\" role=\"alert\">").append(escape(error)).append("</p>");
        }
        if (scores != null) {
            html.append("""
                    <div class="results-heading"><h2>Your movie picks</h2>
                    <p class="muted">Scores show relative ranking, not 0-5 ratings.</p></div>
                    """);
            group(html, "Recommended movies", "Based on the movies you rated.", scores);
        }
        html.append("""
                <section class="panel search-panel" aria-labelledby="rating-title">
                <div class="panel-heading"><h2 id="rating-title">Rate movies</h2>
                <p class="muted">Choose from the most-rated MovieLens movies.
                Ratings range from 0.5 to 5; leave other movies unrated.</p></div>
                """);
        if (movies.isEmpty()) {
            return html.append("<p class=\"muted\">No rated movies are available.</p></section></main></body></html>")
                    .toString();
        }
        html.append("""
                <form method="post" action="/personal"><div class="rating-list">
                """);
        for (Movie movie : movies) {
            html.append("<label class=\"rating-row\"><span>").append(escape(movie.title()))
                    .append("</span><select name=\"movie_").append(movie.id())
                    .append("\"><option value=\"\">Not rated</option>");
            for (int halfStars = 1; halfStars <= 10; halfStars++) {
                double value = halfStars / 2.0;
                html.append("<option value=\"").append(value).append("\"");
                if (Double.valueOf(value).equals(ratings.get(movie.id()))) {
                    html.append(" selected");
                }
                html.append(">").append(value).append("</option>");
            }
            html.append("</select></label>");
        }
        return html.append("</div><button type=\"submit\">Find my movies</button></form>")
                .append("</section></main></body></html>").toString();
    }

    private static void field(StringBuilder html, String name, String label, int value) {
        html.append("<label>").append(label).append("<input name=\"").append(name)
                .append("\" type=\"number\" min=\"1\" required value=\"").append(value)
                .append("\"></label>");
    }

    private static void group(StringBuilder html, String name, String description, List<MovieScore> scores) {
        html.append("<section class=\"panel result-panel\"><h3>").append(name)
                .append("</h3><p class=\"muted\">").append(description).append("</p>");
        if (scores.isEmpty()) {
            html.append("<p class=\"muted\">No movies in this group.</p>");
        } else {
            html.append("<ol>");
            for (MovieScore score : scores) {
                html.append("<li><div class=\"movie-info\"><span class=\"movie-title\">")
                        .append(escape(score.movie().title()))
                        .append("</span><span class=\"movie-id\">Movie ID ")
                        .append(score.movie().id())
                        .append("</span></div><div class=\"score\"><span class=\"score-label\">Score</span><strong>")
                        .append(String.format(Locale.ROOT, "%,.1f", score.score()))
                        .append("</strong></div></li>");
            }
            html.append("</ol>");
        }
        html.append("</section>");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("Content-Security-Policy",
                "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
