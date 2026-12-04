// This file contains AI-generated code.
package movies;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Checks US release priority, catalog overrides, and resumable updates. */
public final class UsCertificationTest {
    private UsCertificationTest() {
    }

    /** Runs the full update against local TMDB responses with no account or internet. */
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("us-certifications-");
        Path catalogPath = directory.resolve("movies.csv");
        Files.writeString(catalogPath,
                "Id,Title,Year,Director,Certificate,RuntimeMinutes,Genres,PublicRating,Votes\n"
                + "one,Theatrical,1900,Test Director,A,100,Drama,7.0,1000\n"
                + "two,Digital,1900,Test Director,U,100,Drama,7.0,1000\n"
                + "three,Physical,1900,Test Director,,100,Drama,7.0,1000\n"
                + "four,Conflict,1900,Test Director,UA,100,Drama,7.0,1000\n"
                + "five,Unmatched,1900,Test Director,R,100,Drama,7.0,1000\n"
                + "six,Limited,1900,Test Director,A,100,Drama,7.0,1000\n");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger requests = new AtomicInteger();
        AtomicBoolean unmatchedNowAvailable = new AtomicBoolean();
        server.createContext("/search/movie", exchange -> {
            requests.incrementAndGet();
            String query = exchange.getRequestURI().getRawQuery();
            String title = query.substring(query.indexOf("query=") + 6).split("&")[0];
            int id = switch (title) {
                case "Theatrical" -> 1;
                case "Digital" -> 2;
                case "Physical" -> 3;
                case "Conflict" -> 4;
                case "Limited" -> 6;
                case "Unmatched" -> unmatchedNowAvailable.get() ? 5 : 0;
                default -> 0;
            };
            String result = id == 0 ? "" : "{\"id\":" + id + ",\"title\":\"" + title
                    + "\",\"poster_path\":null}";
            send(exchange, "{\"results\":[" + result + "]}");
        });
        server.createContext("/movie/", exchange -> {
            requests.incrementAndGet();
            String[] segments = exchange.getRequestURI().getPath().split("/");
            int id = Integer.parseInt(segments[2]);
            if (segments[3].equals("credits")) {
                send(exchange, "{\"crew\":[{\"job\":\"Director\",\"name\":\"Test Director\"}]}");
                return;
            }
            String releases = switch (id) {
                case 1 -> release(3, "PG-13") + "," + release(4, "R");
                case 2 -> release(4, "R") + "," + release(5, "PG");
                case 3 -> release(5, "PG");
                case 6 -> release(2, "PG") + "," + release(4, "R");
                case 5 -> release(3, "PG");
                default -> release(3, "PG-13") + "," + release(3, "R");
            };
            send(exchange, "{\"results\":[{\"iso_3166_1\":\"US\",\"release_dates\":["
                    + releases + "]}]}");
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            PosterService tmdb = new PosterService(directory, "test-token",
                    URI.create(base + "/search/movie"), URI.create(base + "/movie/"),
                    URI.create(base + "/images/"), 1024);
            UsCertificationStore store = UsCertificationStore.load(
                    directory.resolve("us_certifications.csv"));
            MovieCatalog original = MovieCatalog.load(catalogPath);
            ByteArrayOutputStream log = new ByteArrayOutputStream();
            EnrichCatalog.update(original.movies(), store, tmdb, new PrintStream(log));
            check(store.get("one").rating().equals("PG-13"), "theatrical rating wins");
            check(store.get("two").rating().equals("R"), "digital precedes physical");
            check(store.get("three").rating().equals("PG"), "physical rating is used when needed");
            check(store.get("six").rating().equals("PG"), "limited theatrical precedes digital");
            check(store.get("four").status() == UsCertificationStore.Status.CONFLICT,
                    "conflicting ratings at one priority are not chosen");
            check(store.get("five").status() == UsCertificationStore.Status.UNMATCHED,
                    "an unmatched movie keeps its original certificate");
            MovieCatalog enriched = MovieCatalog.load(catalogPath);
            check(enriched.get("one").certificate().equals("PG-13"), "GUI and CLI load verified rating");
            check(enriched.get("two").certificate().equals("R"), "digital rating overrides source");
            check(enriched.get("four").certificate().equals("UA"), "conflict preserves source");
            List<Recommender.Result> pgMovies = new Recommender(enriched)
                    .recommend(Map.of(), null, "PG", 10);
            check(pgMovies.stream().anyMatch(result -> result.movie().id().equals("three")),
                    "age filter includes a verified PG movie");
            check(pgMovies.stream().noneMatch(result -> result.movie().id().equals("one")),
                    "age filter excludes a verified PG-13 movie");
            int previousRequests = requests.get();
            EnrichCatalog.update(original.movies(), UsCertificationStore.load(
                    directory.resolve("us_certifications.csv")), tmdb, new PrintStream(log));
            check(requests.get() == previousRequests, "second run resumes without repeated requests");
            unmatchedNowAvailable.set(true);
            EnrichCatalog.update(original.movies(), UsCertificationStore.load(
                    directory.resolve("us_certifications.csv")), tmdb, new PrintStream(log), true);
            check(requests.get() > previousRequests, "retry option revisits unmatched movies");
            check(MovieCatalog.load(catalogPath).get("five").certificate().equals("PG"),
                    "a newly matched movie gains its US rating without changing the source catalog");
            System.out.println("All US certification checks passed.");
        } finally {
            server.stop(0);
            try (var paths = Files.walk(directory)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException exception) {
                        throw new IllegalStateException(exception);
                    }
                });
            }
        }
    }

    /** Builds one TMDB release record for the requested priority. */
    private static String release(int type, String certification) {
        return "{\"type\":" + type + ",\"certification\":\"" + certification + "\"}";
    }

    /** Returns a deterministic JSON body from the local server. */
    private static void send(HttpExchange exchange, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    /** Fails with the specific expected behavior. */
    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
