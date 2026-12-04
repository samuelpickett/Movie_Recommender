// This file contains AI-generated code.
package movies;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Matches TMDB movies, fetches posters and US certifications, and bounds image storage. */
public final class PosterService {
    static final long MAX_CACHE_BYTES = 50L * 1024 * 1024;
    private static final String MATCH_VERSION = "director-v2";
    private static final URI SEARCH_URI = URI.create("https://api.themoviedb.org/3/search/movie");
    private static final URI CREDITS_URI = URI.create("https://api.themoviedb.org/3/movie/");
    private static final URI IMAGE_URI = URI.create("https://image.tmdb.org/t/p/w342/");
    private final Path cacheDirectory;
    private final Path matchesPath;
    private final String accessToken;
    private final URI searchUri;
    private final URI creditsUri;
    private final URI imageUri;
    private final long maximumCacheBytes;
    private final HttpClient client;
    private final ExecutorService workers;
    private final Map<String, CompletableFuture<BufferedImage>> requests = new ConcurrentHashMap<>();
    private final Properties matches = new Properties();

    /** Configures the personal poster cache beside the local movie catalog. */
    public PosterService(Path dataDirectory, String accessToken) {
        this(dataDirectory, accessToken, SEARCH_URI, CREDITS_URI, IMAGE_URI, MAX_CACHE_BYTES);
    }

    /** Uses a small limit in focused cache tests without changing the app's 50 MB cap. */
    PosterService(Path dataDirectory, String accessToken, URI searchUri, URI creditsUri,
                  URI imageUri, long maximumCacheBytes) {
        this.cacheDirectory = dataDirectory.resolve("poster-cache");
        this.matchesPath = dataDirectory.resolve("poster-matches.properties");
        this.accessToken = accessToken == null ? "" : accessToken.trim();
        this.searchUri = searchUri;
        this.creditsUri = creditsUri;
        this.imageUri = imageUri;
        this.maximumCacheBytes = maximumCacheBytes;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.workers = Executors.newFixedThreadPool(3, task -> {
            Thread thread = new Thread(task, "movie-poster-loader");
            thread.setDaemon(true);
            return thread;
        });
        if (Files.isRegularFile(matchesPath)) {
            try (InputStream input = Files.newInputStream(matchesPath)) {
                matches.load(input);
            } catch (IOException ignored) {
                // A damaged optional match file only causes fresh lookups.
            }
        }
    }

    /** Calls back on Swing's event thread when a cached or downloaded poster is ready. */
    public void request(Movie movie, Consumer<BufferedImage> onLoaded) {
        CompletableFuture<BufferedImage> request = requests.computeIfAbsent(movie.id(),
                id -> CompletableFuture.supplyAsync(() -> load(movie), workers));
        // Keep only active work in memory; completed cards can reload from the disk cache.
        request.whenComplete((image, error) -> requests.remove(movie.id(), request));
        request.thenAccept(image -> SwingUtilities.invokeLater(() -> onLoaded.accept(image)));
    }

    /** Reports whether new posters can be fetched from TMDB in this session. */
    public boolean hasAccessToken() {
        return !accessToken.isEmpty();
    }

    /** Reuses a verified identity or searches by title, director, genre, and runtime. */
    PosterMatch findMatch(Movie movie) throws IOException, InterruptedException {
        PosterMatch saved = savedMatch(movie.id());
        return saved == null ? search(movie) : saved;
    }

    /** Gets the preferred US certification from a matched movie's release records. */
    Certification fetchUsCertification(String tmdbId) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(creditsUri.resolve(tmdbId + "/release_dates"))
                .timeout(Duration.ofSeconds(12))
                .header("Authorization", "Bearer " + accessToken).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("TMDB release dates request failed: " + response.statusCode());
        }
        return selectUsCertification(new JsonReader(response.body()).readValue());
    }

    /** Uses theatrical, limited theatrical, digital, then physical US entries. */
    static Certification selectUsCertification(Object parsed) {
        if (!(parsed instanceof Map<?, ?> root) || !(root.get("results") instanceof List<?> results)) {
            return new Certification("", UsCertificationStore.Status.NO_US_RATING);
        }
        for (int type : new int[] {3, 2, 4, 5}) {
            java.util.Set<String> ratings = new java.util.HashSet<>();
            for (Object result : results) {
                if (!(result instanceof Map<?, ?> region) || !"US".equals(region.get("iso_3166_1"))
                        || !(region.get("release_dates") instanceof List<?> releases)) {
                    continue;
                }
                for (Object release : releases) {
                    if (release instanceof Map<?, ?> entry && entry.get("type") instanceof Number releaseType
                            && releaseType.intValue() == type
                            && entry.get("certification") instanceof String rating
                            && UsCertificationStore.isUsRating(rating)) {
                        ratings.add(rating);
                    }
                }
            }
            if (ratings.size() > 1) {
                return new Certification("", UsCertificationStore.Status.CONFLICT);
            }
            if (ratings.size() == 1) {
                return new Certification(ratings.iterator().next(), UsCertificationStore.Status.VERIFIED);
            }
        }
        return new Certification("", UsCertificationStore.Status.NO_US_RATING);
    }

    /** Uses the local image first, then a saved match, then a conservative title search. */
    private BufferedImage load(Movie movie) {
        Path imagePath = cacheDirectory.resolve(fileName(movie.id()));
        try {
            BufferedImage cached = readImage(imagePath);
            if (cached != null) {
                try {
                    Files.setLastModifiedTime(imagePath, FileTime.fromMillis(System.currentTimeMillis()));
                } catch (IOException ignored) {
                    // A readable cache remains useful even if its access time cannot update.
                }
                return cached;
            }
            if (accessToken.isEmpty()) {
                return null;
            }
            PosterMatch match = savedMatch(movie.id());
            if (match == null) {
                match = search(movie);
                if (match == null) {
                    return null;
                }
                try {
                    saveMatch(movie.id(), match);
                } catch (IOException ignored) {
                    // A read-only match directory must not hide a successfully found poster.
                }
            }
            if (match.posterPath().isEmpty()) {
                return null;
            }
            byte[] bytes = fetchImage(match.posterPath());
            if (bytes.length > maximumCacheBytes) {
                return null;
            }
            BufferedImage image = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (image != null) {
                try {
                    cache(imagePath, bytes);
                } catch (IOException ignored) {
                    // The image remains usable for this session when the cache is unwritable.
                }
            }
            return image;
        } catch (IOException | InterruptedException | RuntimeException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return null;
        }
    }

    /** Reads a cached file, allowing a corrupt image to be fetched again. */
    private static BufferedImage readImage(Path path) {
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException exception) {
            return null;
        }
    }

    /** Reuses only matches verified with the current director-based rule. */
    private synchronized PosterMatch savedMatch(String movieId) {
        String value = matches.getProperty(movieId);
        if (value == null) {
            return null;
        }
        String[] fields = value.split("\\|", 3);
        if (fields.length != 3 || !MATCH_VERSION.equals(fields[0])
                || !fields[1].matches("\\d+")
                || (!fields[2].isEmpty() && !validPosterPath(fields[2]))) {
            return null;
        }
        return new PosterMatch(fields[1], fields[2]);
    }

    /** Persists a selected match without changing catalog or rating files. */
    private synchronized void saveMatch(String movieId, PosterMatch match) throws IOException {
        matches.setProperty(movieId, MATCH_VERSION + "|" + match.tmdbId() + "|" + match.posterPath());
        Files.createDirectories(matchesPath.getParent());
        Path temporary = Files.createTempFile(matchesPath.getParent(), "poster-matches-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                matches.store(output, "TMDB poster matches by local movie ID");
            }
            Files.move(temporary, matchesPath, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Searches titles and directors, using genre and runtime only to resolve duplicates. */
    private PosterMatch search(Movie movie) throws IOException, InterruptedException {
        if (movie.director().isBlank()) {
            return null;
        }
        String query = URLEncoder.encode(movie.title(), StandardCharsets.UTF_8);
        URI uri = URI.create(searchUri + "?query=" + query + "&language=en-US&include_adult=false");
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + accessToken).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("TMDB movie search failed: " + response.statusCode());
        }
        Object parsed = new JsonReader(response.body()).readValue();
        if (!(parsed instanceof Map<?, ?> root) || !(root.get("results") instanceof List<?> results)) {
            return null;
        }
        List<PosterMatch> titleMatches = new ArrayList<>();
        for (Object result : results) {
            if (!(result instanceof Map<?, ?> item) || !(item.get("id") instanceof Number id)) {
                continue;
            }
            String path = item.get("poster_path") instanceof String posterPath
                    && validPosterPath(posterPath) ? posterPath : "";
            String title = item.get("title") instanceof String value ? value : "";
            String original = item.get("original_title") instanceof String value ? value : "";
            PosterMatch match = new PosterMatch(id.toString(), path);
            if (sameText(movie.title(), title) || sameText(movie.title(), original)) {
                titleMatches.add(match);
            }
        }
        List<PosterMatch> directorMatches = matchesByDirector(titleMatches, movie.director());
        if (directorMatches.size() == 1) {
            return directorMatches.get(0);
        }
        return directorMatches.size() > 1 ? matchByGenreAndRuntime(directorMatches, movie) : null;
    }

    /** Accepts one duplicate only when its animation type, genre, and runtime agree with the catalog. */
    private PosterMatch matchByGenreAndRuntime(List<PosterMatch> candidates, Movie movie)
            throws IOException, InterruptedException {
        List<PosterMatch> plausible = new ArrayList<>();
        boolean catalogAnimated = movie.genres().stream().anyMatch(genre -> sameText(genre, "Animation"));
        for (PosterMatch candidate : candidates) {
            HttpRequest request = HttpRequest.newBuilder(creditsUri.resolve(candidate.tmdbId() + "?language=en-US"))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + accessToken).GET().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("TMDB movie details request failed: " + response.statusCode());
            }
            Object parsed = new JsonReader(response.body()).readValue();
            if (!(parsed instanceof Map<?, ?> details)
                    || !(details.get("runtime") instanceof Number runtime)
                    || !(details.get("genres") instanceof List<?> genres)
                    || Math.abs((long) movie.runtimeMinutes() - runtime.longValue()) > 10) {
                continue;
            }
            boolean candidateAnimated = genres.stream().anyMatch(genre ->
                    genre instanceof Map<?, ?> item && item.get("name") instanceof String name
                            && sameText(name, "Animation"));
            boolean sharedGenre = genres.stream().anyMatch(genre ->
                    genre instanceof Map<?, ?> item && item.get("name") instanceof String name
                            && movie.genres().stream().anyMatch(local -> sameText(local, name)));
            if (catalogAnimated == candidateAnimated && sharedGenre) {
                plausible.add(candidate);
            }
        }
        return plausible.size() == 1 ? plausible.get(0) : null;
    }

    /** Checks credits for a director match, leaving multiple matches unresolved. */
    private List<PosterMatch> matchesByDirector(List<PosterMatch> candidates, String catalogDirector)
            throws IOException, InterruptedException {
        List<PosterMatch> matched = new ArrayList<>();
        for (PosterMatch candidate : candidates) {
            if (hasDirectorCredit(candidate.tmdbId(), catalogDirector)) {
                matched.add(candidate);
            }
        }
        return matched;
    }

    /** Reads the credited directors for a movie, including co-directors. */
    private boolean hasDirectorCredit(String movieId, String catalogDirector)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(creditsUri.resolve(movieId + "/credits"))
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + accessToken).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("TMDB credits request failed: " + response.statusCode());
        }
        Object parsed = new JsonReader(response.body()).readValue();
        if (!(parsed instanceof Map<?, ?> root) || !(root.get("crew") instanceof List<?> crew)) {
            return false;
        }
        for (Object member : crew) {
            if (member instanceof Map<?, ?> person && "Director".equals(person.get("job"))
                    && person.get("name") instanceof String name) {
                for (String catalogName : catalogDirector.split(",|&|(?i)\\band\\b")) {
                    if (sameText(catalogName, name)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Compares names and titles while ignoring case, accents, and punctuation. */
    private static boolean sameText(String left, String right) {
        String normalizedLeft = java.text.Normalizer.normalize(left, java.text.Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "").replaceAll("[^\\p{Alnum}]", "").toLowerCase(java.util.Locale.ROOT);
        String normalizedRight = java.text.Normalizer.normalize(right, java.text.Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "").replaceAll("[^\\p{Alnum}]", "").toLowerCase(java.util.Locale.ROOT);
        return !normalizedLeft.isEmpty() && normalizedLeft.equals(normalizedRight);
    }

    /** Restricts paths loaded from a local mapping to TMDB-style poster paths. */
    private static boolean validPosterPath(String path) {
        return path.matches("/[A-Za-z0-9_-]+\\.(jpg|jpeg|png|webp)");
    }

    /** Downloads a card-sized image only from the configured image host. */
    private byte[] fetchImage(String posterPath) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(imageUri.resolve(posterPath.substring(1)))
                .timeout(Duration.ofSeconds(8)).GET().build();
        HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("TMDB image request failed: " + response.statusCode());
        }
        return response.body();
    }

    /** Writes one image and evicts the oldest files until the 50 MB cap is met. */
    private void cache(Path imagePath, byte[] bytes) throws IOException {
        Files.createDirectories(cacheDirectory);
        Path temporary = Files.createTempFile(cacheDirectory, "poster-", ".tmp");
        try {
            Files.write(temporary, bytes);
            Files.move(temporary, imagePath, StandardCopyOption.REPLACE_EXISTING);
            trimCache();
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Discards obsolete year-based images, then keeps director-verified images under the cap. */
    private synchronized void trimCache() throws IOException {
        List<Path> images;
        try (var files = Files.list(cacheDirectory)) {
            images = files.filter(path -> path.getFileName().toString().endsWith(".img"))
                    .sorted(Comparator.comparing(path -> {
                        try {
                            return Files.getLastModifiedTime(path);
                        } catch (IOException exception) {
                            return FileTime.fromMillis(0);
                        }
                    })).toList();
        }
        long total = 0;
        for (Path image : images) {
            if (!image.getFileName().toString().startsWith(MATCH_VERSION + "-")) {
                Files.deleteIfExists(image);
                continue;
            }
            total += Files.size(image);
        }
        for (Path image : images) {
            if (!image.getFileName().toString().startsWith(MATCH_VERSION + "-")) {
                continue;
            }
            if (total <= maximumCacheBytes) {
                break;
            }
            long size = Files.size(image);
            Files.deleteIfExists(image);
            total -= size;
        }
    }

    /** Names director-verified images separately from earlier year-based cache files. */
    private static String fileName(String movieId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((MATCH_VERSION + ":" + movieId).getBytes(StandardCharsets.UTF_8));
            return MATCH_VERSION + "-" + java.util.HexFormat.of().formatHex(digest) + ".img";
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    record PosterMatch(String tmdbId, String posterPath) {
    }

    record Certification(String rating, UsCertificationStore.Status status) {
    }

    /** Parses the small set of standard JSON values in TMDB search responses. */
    private static final class JsonReader {
        private final String source;
        private int position;

        /** Starts a parser at the beginning of one TMDB JSON response. */
        private JsonReader(String source) {
            this.source = source;
        }

        /** Reads one JSON value, including nested result objects and arrays. */
        private Object readValue() {
            skipWhitespace();
            char next = source.charAt(position);
            if (next == '{') {
                return readObject();
            }
            if (next == '[') {
                return readArray();
            }
            if (next == '"') {
                return readString();
            }
            int start = position;
            while (position < source.length() && ",]} \t\r\n".indexOf(source.charAt(position)) < 0) {
                position++;
            }
            String literal = source.substring(start, position);
            if (literal.equals("null")) {
                return null;
            }
            if (literal.equals("true") || literal.equals("false")) {
                return Boolean.parseBoolean(literal);
            }
            if (literal.contains(".") || literal.contains("e") || literal.contains("E")) {
                return Double.parseDouble(literal);
            }
            return Long.parseLong(literal);
        }

        /** Collects named JSON fields while preserving each field's value type. */
        private Map<String, Object> readObject() {
            Map<String, Object> fields = new java.util.HashMap<>();
            position++;
            skipWhitespace();
            while (source.charAt(position) != '}') {
                String name = readString();
                skipWhitespace();
                position++;
                fields.put(name, readValue());
                skipWhitespace();
                if (source.charAt(position) == ',') {
                    position++;
                    skipWhitespace();
                } else {
                    break;
                }
            }
            position++;
            return fields;
        }

        /** Reads each search result in order. */
        private List<Object> readArray() {
            List<Object> values = new ArrayList<>();
            position++;
            skipWhitespace();
            while (source.charAt(position) != ']') {
                values.add(readValue());
                skipWhitespace();
                if (source.charAt(position) == ',') {
                    position++;
                    skipWhitespace();
                } else {
                    break;
                }
            }
            position++;
            return values;
        }

        /** Decodes JSON escapes so movie titles compare correctly. */
        private String readString() {
            StringBuilder value = new StringBuilder();
            position++;
            while (source.charAt(position) != '"') {
                char character = source.charAt(position++);
                if (character == '\\') {
                    character = source.charAt(position++);
                    switch (character) {
                        case 'n' -> character = '\n';
                        case 'r' -> character = '\r';
                        case 't' -> character = '\t';
                        case 'b' -> character = '\b';
                        case 'f' -> character = '\f';
                        case 'u' -> {
                            value.append((char) Integer.parseInt(source.substring(position, position + 4), 16));
                            position += 4;
                            continue;
                        }
                        default -> { }
                    }
                }
                value.append(character);
            }
            position++;
            return value.toString();
        }

        /** Moves to the next JSON token. */
        private void skipWhitespace() {
            while (position < source.length() && Character.isWhitespace(source.charAt(position))) {
                position++;
            }
        }
    }
}
