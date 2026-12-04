// This file contains AI-generated code.
package movies;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Updates US film certifications for the catalog before launching the app. */
public final class EnrichCatalog {
    private static final int WORKERS = 16;
    private static final int CHECKPOINT_EVERY = 25;
    private static final int MAX_CONSECUTIVE_FAILURES = 12;

    private EnrichCatalog() {
    }

    /** Loads the local token and resumes or retries unmatched catalog entries. */
    public static void main(String[] args) {
        Path catalogPath = Path.of("data", "movies.csv");
        boolean retryUnmatched = false;
        for (String argument : args) {
            if ("--retry-unmatched".equals(argument)) {
                retryUnmatched = true;
            } else {
                catalogPath = Path.of(argument);
            }
        }
        String token = GuiMain.readPosterToken(Path.of(".env"),
                System.getenv("TMDB_READ_ACCESS_TOKEN"));
        if (token.isBlank()) {
            System.err.println("Add TMDB_READ_ACCESS_TOKEN to .env before updating US ratings.");
            System.exit(1);
        }
        try {
            MovieCatalog catalog = MovieCatalog.load(catalogPath);
            Path outputPath = catalogPath.resolveSibling("us_certifications.csv");
            UsCertificationStore store = UsCertificationStore.load(outputPath);
            PosterService tmdb = new PosterService(catalogPath.toAbsolutePath().getParent(), token);
            update(catalog.movies(), store, tmdb, System.out, retryUnmatched);
        } catch (IOException | InterruptedException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("US rating update stopped: " + exception.getMessage());
            System.exit(1);
        }
    }

    /** Processes previously unchecked movies while preserving saved results. */
    static void update(List<Movie> movies, UsCertificationStore store, PosterService tmdb,
                       PrintStream output) throws IOException, InterruptedException {
        update(movies, store, tmdb, output, false);
    }

    /** Optionally revisits unmatched movies with sixteen bounded requests in flight. */
    static void update(List<Movie> movies, UsCertificationStore store, PosterService tmdb,
                       PrintStream output, boolean retryUnmatched) throws IOException, InterruptedException {
        List<Movie> pending = movies.stream().filter(movie -> {
            UsCertificationStore.Entry previous = store.get(movie.id());
            return previous == null || (retryUnmatched
                    && previous.status() == UsCertificationStore.Status.UNMATCHED);
        }).toList();
        output.printf("US rating update: %,d already checked; %,d remaining.%n",
                movies.size() - pending.size(), pending.size());
        if (pending.isEmpty()) {
            return;
        }
        ExecutorService workers = Executors.newFixedThreadPool(WORKERS);
        CompletionService<Lookup> results = new ExecutorCompletionService<>(workers);
        Iterator<Movie> queue = pending.iterator();
        int active = 0;
        int completed = 0;
        int verified = 0;
        int unmatched = 0;
        int unresolved = 0;
        int consecutiveFailures = 0;
        try {
            while (active < WORKERS && queue.hasNext()) {
                Movie movie = queue.next();
                results.submit(() -> lookUp(movie, tmdb));
                active++;
            }
            while (active > 0) {
                Lookup lookup;
                try {
                    lookup = results.take().get();
                } catch (ExecutionException exception) {
                    throw new IOException("Unexpected lookup failure", exception.getCause());
                }
                active--;
                if (lookup.entry() == null) {
                    consecutiveFailures++;
                    output.printf("Temporary TMDB error for %s: %s%n",
                            lookup.movie().title(), lookup.error());
                } else {
                    consecutiveFailures = 0;
                    store.put(lookup.entry());
                    completed++;
                    switch (lookup.entry().status()) {
                        case VERIFIED -> verified++;
                        case UNMATCHED -> unmatched++;
                        case NO_US_RATING, CONFLICT -> unresolved++;
                    }
                    if (completed % CHECKPOINT_EVERY == 0) {
                        store.save();
                        output.printf("Checked %,d / %,d remaining movies; %,d US ratings saved.%n",
                                completed, pending.size(), verified);
                    }
                }
                if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                    throw new IOException("TMDB failed repeatedly; progress is saved. Run the update again later.");
                }
                if (queue.hasNext()) {
                    Movie movie = queue.next();
                    results.submit(() -> lookUp(movie, tmdb));
                    active++;
                }
            }
        } finally {
            workers.shutdownNow();
            store.save();
        }
        output.printf("Update complete: %,d new US ratings; %,d without a unique movie match; "
                + "%,d without a usable US rating; %,d temporary errors. Run again to retry errors.%n",
                verified, unmatched, unresolved, pending.size() - completed);
    }

    /** Retries transient lookup failures without marking a movie as unmatched. */
    private static Lookup lookUp(Movie movie, PosterService tmdb) {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                PosterService.PosterMatch match = tmdb.findMatch(movie);
                if (match == null) {
                    return new Lookup(movie, new UsCertificationStore.Entry(
                            movie.id(), "", "", UsCertificationStore.Status.UNMATCHED), "");
                }
                PosterService.Certification certification = tmdb.fetchUsCertification(match.tmdbId());
                return new Lookup(movie, new UsCertificationStore.Entry(movie.id(), match.tmdbId(),
                        certification.rating(), certification.status()), "");
            } catch (IOException exception) {
                if (attempt == 2) {
                    return new Lookup(movie, null, exception.getMessage());
                }
                try {
                    Thread.sleep(500L << attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return new Lookup(movie, null, "interrupted");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return new Lookup(movie, null, "interrupted");
            }
        }
        return new Lookup(movie, null, "lookup did not complete");
    }

    private record Lookup(Movie movie, UsCertificationStore.Entry entry, String error) {
    }
}
