// This file contains AI-generated code.
package movies;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

/** Exercises director matching, offline reuse, ambiguity, and bounded storage. */
public final class PosterServiceTest {
    private PosterServiceTest() {
    }

    /** Runs a local fake TMDB endpoint without a real account or internet connection. */
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("poster-service-");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] image = samplePng();
        AtomicInteger searches = new AtomicInteger();
        AtomicInteger credits = new AtomicInteger();
        AtomicInteger images = new AtomicInteger();
        AtomicReference<String> imagePath = new AtomicReference<>();
        server.createContext("/search/movie", exchange -> {
            searches.incrementAndGet();
            String query = exchange.getRequestURI().getRawQuery();
            String results = query.contains("Twin")
                    ? "[ {\"id\":1,\"title\":\"Twin\",\"release_date\":\"2024-01-01\",\"poster_path\":\"/one.png\"},"
                    + "{\"id\":2,\"title\":\"Twin\",\"release_date\":\"2024-02-01\",\"poster_path\":\"/two.png\"} ]"
                    : query.contains("Clone")
                    ? "[{\"id\":3,\"title\":\"Clone\",\"poster_path\":\"/three.png\"},"
                    + "{\"id\":4,\"title\":\"Clone\",\"poster_path\":\"/four.png\"}]"
                    : query.contains("Dragon")
                    ? "[{\"id\":5,\"title\":\"Dragon\",\"poster_path\":\"/five.png\"},"
                    + "{\"id\":6,\"title\":\"Dragon\",\"poster_path\":\"/six.png\"}]"
                    : query.contains("Other")
                    ? "[{\"id\":43,\"title\":\"Other Film\",\"release_date\":\"2024-01-01\",\"poster_path\":\"/other.png\"}]"
                    : "[{\"id\":42,\"title\":\"Sample Movie\",\"release_date\":\"2024-01-01\",\"poster_path\":\"/sample.png\"}]";
            send(exchange, ("{\"results\":" + results + "}").getBytes(StandardCharsets.UTF_8),
                    "application/json");
        });
        server.createContext("/movie/", exchange -> {
            String[] segments = exchange.getRequestURI().getPath().split("/");
            String id = segments[2];
            if (segments.length == 3) {
                String details = switch (id) {
                    case "5" -> "{\"runtime\":98,\"genres\":[{\"name\":\"Animation\"},"
                            + "{\"name\":\"Adventure\"}]}";
                    case "6" -> "{\"runtime\":126,\"genres\":[{\"name\":\"Action\"},"
                            + "{\"name\":\"Adventure\"}]}";
                    default -> "{\"runtime\":100,\"genres\":[{\"name\":\"Drama\"}]}";
                };
                send(exchange, details.getBytes(StandardCharsets.UTF_8), "application/json");
                return;
            }
            credits.incrementAndGet();
            String director = id.equals("1") ? "Different Director" : "Director";
            String body = "{\"crew\":[{\"job\":\"Director\",\"name\":\"" + director + "\"}]}";
            send(exchange, body.getBytes(StandardCharsets.UTF_8), "application/json");
        });
        server.createContext("/images/", exchange -> {
            images.incrementAndGet();
            imagePath.set(exchange.getRequestURI().getPath());
            send(exchange, image, "image/png");
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            URI searchUri = URI.create(base + "/search/movie");
            URI creditsUri = URI.create(base + "/movie/");
            URI imageUri = URI.create(base + "/images/");
            long limit = image.length + 10L;
            Movie sample = movie("sample", "Sample Movie");
            PosterService online = new PosterService(directory, "test-token",
                    searchUri, creditsUri, imageUri, limit);
            check(awaitImage(online, sample) != null, "matching title and director ignores a bad year");
            check(searches.get() == 1 && credits.get() == 1 && images.get() == 1,
                    "poster requires title, director, and image requests");

            try (var files = Files.list(directory.resolve("poster-cache"))) {
                Files.delete(files.findFirst().orElseThrow());
            }
            PosterService rematched = new PosterService(directory, "test-token",
                    searchUri, creditsUri, imageUri, limit);
            check(awaitImage(rematched, sample) != null, "saved TMDB match redownloads an evicted image");
            check(searches.get() == 1 && credits.get() == 1 && images.get() == 2,
                    "saved director match avoids another search and credits check");

            PosterService offline = new PosterService(directory, "",
                    searchUri, creditsUri, imageUri, limit);
            check(awaitImage(offline, sample) != null, "saved image appears without a token or network");
            check(searches.get() == 1 && images.get() == 2, "offline copy does not make a request");

            check(awaitImage(online, movie("twin", "Twin")) != null,
                    "director resolves movies sharing a title");
            check(imagePath.get().endsWith("/two.png"), "matching director selects the right version");
            check(awaitImage(online, movie("clone", "Clone")) == null,
                    "two movies with the same title and director remain ambiguous");
            check(images.get() == 3, "ambiguous title and director do not download a poster");

            Movie animated = movie("dragon", "Dragon", 98, List.of("Animation", "Adventure"));
            check(awaitImage(online, animated) != null,
                    "genre and runtime identify the animated movie despite a bad catalog year");
            check(imagePath.get().endsWith("/five.png"), "animated poster is selected over live action");
            Movie inconsistent = movie("dragon-inconsistent", "Dragon", 126,
                    List.of("Animation", "Adventure"));
            check(awaitImage(online, inconsistent) == null,
                    "animation and runtime must agree on the same candidate");

            check(awaitImage(online, movie("other", "Other Film")) != null,
                    "a second movie receives its own poster");
            checkLegacyMatchesAreRechecked(directory.resolve("legacy"), image,
                    searchUri, creditsUri, imageUri, limit, searches);
            long cachedBytes;
            try (var files = Files.list(directory.resolve("poster-cache"))) {
                cachedBytes = files.filter(Files::isRegularFile).mapToLong(path -> {
                    try {
                        return Files.size(path);
                    } catch (IOException exception) {
                        throw new IllegalStateException(exception);
                    }
                }).sum();
            }
            check(cachedBytes <= limit, "old poster files are evicted at the limit");
            System.out.println("All poster checks passed.");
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

    /** Waits for the service's Swing callback without blocking the event thread. */
    private static BufferedImage awaitImage(PosterService service, Movie movie) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<BufferedImage> result = new AtomicReference<>();
        service.request(movie, image -> {
            result.set(image);
            latch.countDown();
        });
        check(latch.await(10, TimeUnit.SECONDS), "poster callback completes");
        return result.get();
    }

    /** Sends a small deterministic response from the local endpoint. */
    private static void send(HttpExchange exchange, byte[] bytes, String contentType) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    /** Produces a real image that Java can decode from downloaded bytes. */
    private static byte[] samplePng() throws IOException {
        BufferedImage image = new BufferedImage(24, 36, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                image.setRGB(x, y, (x * 3391 + y * 9173) | 0x4A0000);
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    /** Verifies old year-based matches and images cannot bypass director checks. */
    private static void checkLegacyMatchesAreRechecked(Path directory, byte[] image,
            URI searchUri, URI creditsUri, URI imageUri, long limit, AtomicInteger searches)
            throws Exception {
        Files.createDirectories(directory.resolve("poster-cache"));
        Files.writeString(directory.resolve("poster-matches.properties"),
                "sample=999|/wrong.png\n");
        byte[] oldDigest = MessageDigest.getInstance("SHA-256")
                .digest("sample".getBytes(StandardCharsets.UTF_8));
        Path oldImage = directory.resolve("poster-cache")
                .resolve(HexFormat.of().formatHex(oldDigest) + ".img");
        Files.write(oldImage, image);
        int before = searches.get();
        PosterService service = new PosterService(directory, "test-token",
                searchUri, creditsUri, imageUri, limit);
        check(awaitImage(service, movie("sample", "Sample Movie")) != null,
                "old match is replaced with a director-verified poster");
        check(searches.get() == before + 1, "old match triggers a fresh title search");
        Properties saved = new Properties();
        try (var input = Files.newInputStream(directory.resolve("poster-matches.properties"))) {
            saved.load(input);
        }
        check(saved.getProperty("sample").startsWith("director-v2|42|"),
                "saved match records the director verification version");
        check(!Files.exists(oldImage), "obsolete year-based image is removed from the cache");
    }

    /** Makes a catalog item with a deliberately wrong year for matching. */
    private static Movie movie(String id, String title) {
        return movie(id, title, 100, List.of("Drama"));
    }

    /** Varies runtime and genres while keeping a deliberately unreliable catalog year. */
    private static Movie movie(String id, String title, int runtime, List<String> genres) {
        return new Movie(id, title, "1900", "Director", "PG", runtime, genres, 7.0, 1000);
    }

    /** Names a failed behavior in a plain assertion. */
    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
