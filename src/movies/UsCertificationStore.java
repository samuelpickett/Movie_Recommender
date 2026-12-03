// AI-generated code
package movies;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Keeps TMDB-verified US ratings separate from the original catalog CSV. */
public final class UsCertificationStore {
    private static final List<String> HEADER = List.of("MovieId", "TmdbId", "UsRating", "Status");
    private final Path path;
    private final Map<String, Entry> entries;

    /** Retains processed rows in insertion order for resumable catalog updates. */
    private UsCertificationStore(Path path, Map<String, Entry> entries) {
        this.path = path;
        this.entries = entries;
    }

    /** Loads a previous update, or starts an empty one when its file is absent. */
    public static UsCertificationStore load(Path path) throws IOException {
        Map<String, Entry> entries = new LinkedHashMap<>();
        if (!Files.isRegularFile(path)) {
            return new UsCertificationStore(path, entries);
        }
        List<List<String>> rows = Csv.read(path);
        if (rows.isEmpty() || !HEADER.equals(rows.get(0))) {
            throw new IOException("Unexpected US certification header in " + path);
        }
        for (int index = 1; index < rows.size(); index++) {
            List<String> row = rows.get(index);
            if (row.size() != 4) {
                throw new IOException("Invalid US certification row " + (index + 1));
            }
            Status status;
            try {
                status = Status.valueOf(row.get(3));
            } catch (IllegalArgumentException exception) {
                throw new IOException("Unknown US certification status on row " + (index + 1), exception);
            }
            if (row.get(0).isBlank() || (status == Status.VERIFIED
                    && !isUsRating(row.get(2)))) {
                throw new IOException("Invalid US certification row " + (index + 1));
            }
            Entry entry = new Entry(row.get(0), row.get(1), row.get(2), status);
            if (entries.putIfAbsent(entry.movieId(), entry) != null) {
                throw new IOException("Duplicate US certification movie ID: " + entry.movieId());
            }
        }
        return new UsCertificationStore(path, entries);
    }

    /** Returns the saved result for a catalog ID, including unresolved outcomes. */
    public Entry get(String movieId) {
        return entries.get(movieId);
    }

    /** Adds a completed lookup so the next run can skip it. */
    public void put(Entry entry) {
        entries.put(entry.movieId(), entry);
    }

    /** Returns only verified labels for application displays and filtering. */
    public Map<String, String> verifiedRatings() {
        Map<String, String> ratings = new LinkedHashMap<>();
        for (Entry entry : entries.values()) {
            if (entry.status() == Status.VERIFIED) {
                ratings.put(entry.movieId(), entry.rating());
            }
        }
        return Map.copyOf(ratings);
    }

    /** Recognizes the US film ratings supported by the current age filter. */
    static boolean isUsRating(String rating) {
        return List.of("G", "PG", "PG-13", "R", "NC-17").contains(rating);
    }

    /** Writes a complete checkpoint without exposing a partial CSV to the app. */
    public void save() throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        StringBuilder content = new StringBuilder("MovieId,TmdbId,UsRating,Status\n");
        for (Entry entry : entries.values()) {
            content.append(csv(entry.movieId())).append(',')
                    .append(csv(entry.tmdbId())).append(',')
                    .append(csv(entry.rating())).append(',')
                    .append(entry.status()).append('\n');
        }
        Path temporary = Files.createTempFile(parent, "us-certifications-", ".tmp");
        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Quotes a CSV value when a generated or test ID contains punctuation. */
    private static String csv(String value) {
        return value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0
                ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }

    public enum Status { VERIFIED, NO_US_RATING, CONFLICT, UNMATCHED }

    public record Entry(String movieId, String tmdbId, String rating, Status status) {
    }
}
