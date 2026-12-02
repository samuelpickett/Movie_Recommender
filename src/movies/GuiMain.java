// This file contains AI-generated code.
package movies;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Starts the desktop interface with the same catalog and ratings as the CLI. */
public final class GuiMain {
    private GuiMain() {
    }

    /** Loads local data before opening the two-tab movie window. */
    public static void main(String[] args) {
        Path catalogPath = args.length > 0 ? Path.of(args[0]) : Path.of("data", "movies.csv");
        Path ratingsPath = args.length > 1 ? Path.of(args[1]) : Path.of("data", "my_ratings.csv");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception exception) {
            // The standard Swing look and feel remains usable if the system theme is unavailable.
        }

        try {
            MovieCatalog catalog = MovieCatalog.load(catalogPath);
            RatingStore ratings = RatingStore.load(ratingsPath);
            PosterService posters = new PosterService(catalogPath.toAbsolutePath().getParent(),
                    readPosterToken(Path.of(".env"), System.getenv("TMDB_READ_ACCESS_TOKEN")));
            SwingUtilities.invokeLater(() -> showWindow(catalog, ratings, posters));
        } catch (IOException | IllegalArgumentException exception) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Could not open the movie recommender:\n" + exception.getMessage(),
                    "Movie recommender", JOptionPane.ERROR_MESSAGE));
        }
    }

    /** Uses an existing environment token or reads the same setting from a local .env file. */
    static String readPosterToken(Path envFile, String environmentToken) {
        if (environmentToken != null && !environmentToken.isBlank()) {
            return environmentToken.trim();
        }
        if (!Files.isRegularFile(envFile)) {
            return "";
        }
        try {
            for (String line : Files.readAllLines(envFile)) {
                String entry = line.replace("\uFEFF", "").trim();
                if (entry.startsWith("export ")) {
                    entry = entry.substring(7).trim();
                }
                int equals = entry.indexOf('=');
                if (equals < 0 || !entry.substring(0, equals).trim().equals("TMDB_READ_ACCESS_TOKEN")) {
                    continue;
                }
                String value = entry.substring(equals + 1).trim();
                if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"")
                        || value.startsWith("'") && value.endsWith("'"))) {
                    value = value.substring(1, value.length() - 1);
                }
                return value.trim();
            }
        } catch (IOException ignored) {
            // Missing poster configuration never prevents the catalog from opening.
        }
        return "";
    }

    /** Creates the frame on Swing's event thread and displays the application. */
    private static void showWindow(MovieCatalog catalog, RatingStore ratings, PosterService posters) {
        JFrame frame = new JFrame("Movie recommender");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(new MovieRecommenderPanel(catalog, ratings, posters));
        frame.pack();
        frame.setMinimumSize(frame.getSize());
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
