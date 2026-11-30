// This file contains AI-generated code.
package movies;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

/** Exercises the poster gallery and rating popup without opening a window. */
public final class GuiTest {
    /** Runs the GUI flows with temporary rating files and optional layout images. */
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("movie-gui-");
        Path ratingsPath = directory.resolve("my_ratings.csv");
        Path managedPath = directory.resolve("managed_ratings.csv");
        Path blockingFile = directory.resolve("blocking-file");
        Path deleteBlocker = directory.resolve("delete-blocker");
        Path scrolledRatingsPath = directory.resolve("scrolled_ratings.csv");
        try {
            RatingStore ratings = RatingStore.load(ratingsPath);
            MovieCatalog catalog = new MovieCatalog(List.of(
                    movie("sample", "Sample Movie", "PG", "Drama", 7.0, 90),
                    movie("another", "Another Drama", "PG", "Drama", 7.5, 90),
                    movie("comedy", "Comedy Film", "R", "Comedy", 8.0, 120),
                    movie("unknown", "Unknown Film", "", "Horror", 6.0, 90)));
            SwingUtilities.invokeAndWait(() -> exerciseGallery(catalog, ratings, args));
            check(RatingStore.load(ratingsPath).ratings().get("sample") == 4.25,
                    "rating persists in the shared CSV");

            RatingStore managedRatings = RatingStore.load(managedPath);
            managedRatings.rate("sample", 4.5);
            managedRatings.rate("another", 2.0);
            managedRatings.rate("comedy", 3.5);
            managedRatings.rate("old-movie-id", 1.0);
            SwingUtilities.invokeAndWait(() -> exerciseRatedMovieManagement(catalog, managedRatings, args));
            check(!RatingStore.load(managedPath).ratings().containsKey("sample"),
                    "confirmed deletion persists in the CSV");

            Files.createFile(blockingFile);
            RatingStore failingStore = RatingStore.load(blockingFile.resolve("ratings.csv"));
            SwingUtilities.invokeAndWait(() -> exerciseSaveFailure(catalog, failingStore));

            Files.createDirectory(deleteBlocker);
            Path blockedDeletePath = deleteBlocker.resolve("ratings.csv");
            RatingStore failingDeleteStore = RatingStore.load(blockedDeletePath);
            failingDeleteStore.rate("sample", 4.0);
            Files.delete(blockedDeletePath);
            Files.delete(deleteBlocker);
            Files.createFile(deleteBlocker);
            SwingUtilities.invokeAndWait(() -> exerciseDeleteFailure(catalog, failingDeleteStore));

            MovieCatalog fullCatalog = MovieCatalog.load(Path.of("data", "movies.csv"));
            RatingStore emptyStore = RatingStore.load(directory.resolve("catalog-smoke.csv"));
            SwingUtilities.invokeAndWait(() -> exerciseFullCatalog(fullCatalog, emptyStore, args));

            List<Movie> scrolledMovies = new ArrayList<>();
            for (int index = 0; index < 28; index++) {
                scrolledMovies.add(movie("scroll-" + index, "Scroll Movie " + index,
                        "PG", "Drama", 7.0, 90));
            }
            RatingStore scrolledRatings = RatingStore.load(scrolledRatingsPath);
            for (int index = 0; index < 12; index++) {
                scrolledRatings.rate("scroll-" + index, 4.0);
            }
            MovieCatalog scrolledCatalog = new MovieCatalog(scrolledMovies);
            SwingUtilities.invokeAndWait(() -> exerciseScrolledTabs(scrolledCatalog, scrolledRatings));
            System.out.println("All GUI checks passed.");
        } finally {
            Files.deleteIfExists(blockingFile);
            Files.deleteIfExists(deleteBlocker);
            Files.deleteIfExists(ratingsPath);
            Files.deleteIfExists(managedPath);
            Files.deleteIfExists(scrolledRatingsPath);
            Files.deleteIfExists(directory);
        }
    }

    /** Recreates partially visible cards while switching between both scrolled tabs. */
    private static void exerciseScrolledTabs(MovieCatalog catalog, RatingStore ratings) {
        MovieRecommenderPanel panel = new MovieRecommenderPanel(catalog, ratings);
        JTabbedPane tabs = find(panel, "movieTabs", JTabbedPane.class);
        find(panel, "giveRecommendations", JButton.class).doClick();
        panel.setSize(panel.getPreferredSize());
        layoutChildren(panel);

        JPanel recommendations = find(panel, "recommendationResults", JPanel.class);
        JViewport recommendationViewport = (JViewport) SwingUtilities.getAncestorOfClass(
                JViewport.class, recommendations);
        recommendationViewport.setViewPosition(new Point(0, 180));
        tabs.setSelectedIndex(1);
        layoutChildren(panel);

        JPanel rated = find(panel, "searchResults", JPanel.class);
        JViewport ratedViewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, rated);
        ratedViewport.setViewPosition(new Point(0, 180));
        tabs.setSelectedIndex(0);
        layoutChildren(panel);
        checkCardViewportClipping((JButton) recommendations.getComponent(0));
        tabs.setSelectedIndex(1);
        layoutChildren(panel);
        checkCardViewportClipping((JButton) rated.getComponent(0));
    }

    /** Ensures a partially hidden poster never paints above its viewport. */
    private static void checkCardViewportClipping(JButton card) {
        JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, card);
        Rectangle visible = SwingUtilities.convertRectangle(viewport,
                new Rectangle(0, 0, viewport.getWidth(), viewport.getHeight()), card);
        BufferedImage image = new BufferedImage(card.getWidth(), card.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.MAGENTA);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
            // Swing supplies the viewport clip; poster painting must preserve it.
            graphics.clip(visible);
            card.printAll(graphics);
        } finally {
            graphics.dispose();
        }
        check((image.getRGB(100, 50) & 0xFFFFFF) == 0xFF00FF,
                "offscreen part of a scrolled card stays clipped after switching tabs");
        check((image.getRGB(100, 220) & 0xFFFFFF) != 0xFF00FF,
                "visible part of a scrolled card still paints");
    }

    /** Checks rated sorting, edits, confirmed deletion, missing IDs, and search recovery. */
    private static void exerciseRatedMovieManagement(MovieCatalog catalog, RatingStore ratings, String[] args) {
        MovieRecommenderPanel panel = new MovieRecommenderPanel(catalog, ratings);
        JTabbedPane tabs = find(panel, "movieTabs", JTabbedPane.class);
        JPanel results = find(panel, "searchResults", JPanel.class);
        JTextField search = find(panel, "movieSearch", JTextField.class);
        tabs.setSelectedIndex(1);
        check(results.getComponentCount() == 4, "blank search shows every rated movie");
        check(((JButton) results.getComponent(0)).getText().equals("Sample Movie"),
                "highest personal rating is first by default");
        check(((JButton) results.getComponent(3)).getText().contains("old-movie-id"),
                "saved rating missing from catalog stays manageable");
        if (args.length > 5) {
            renderPreview(panel, tabs, 1, Path.of(args[5]));
        }

        find(panel, "ratingSort", JButton.class).doClick();
        check(find(panel, "ageRatingOverlay", JPanel.class).isVisible(), "sort choices open");
        find(panel, "sortLowest", JButton.class).doClick();
        check(((JButton) results.getComponent(0)).getText().contains("old-movie-id"),
                "lowest personal rating is first when selected");
        check(((JButton) results.getComponent(3)).getText().equals("Sample Movie"),
                "highest rating moves to the end");

        ((JButton) results.getComponent(3)).doClick();
        JTextField rating = find(panel, "personalRating", JTextField.class);
        check(rating.getText().equals("4.5"), "saved rating is ready to edit");
        check(find(panel, "deleteRating", JButton.class).isVisible(),
                "rated movie offers deletion");
        rating.setText("0.5");
        find(panel, "saveRating", JButton.class).doClick();
        check(results.getComponentCount() == 4, "editing keeps the rated movie visible");
        check(((JButton) results.getComponent(0)).getText().equals("Sample Movie"),
                "edited rating immediately changes the order");

        ((JButton) results.getComponent(0)).doClick();
        find(panel, "deleteRating", JButton.class).doClick();
        check(find(panel, "deletePrompt", JTextArea.class).getText().contains("Sample Movie"),
                "confirmation names the movie");
        if (args.length > 6) {
            renderPreview(panel, tabs, 1, Path.of(args[6]));
        }
        find(panel, "cancelDelete", JButton.class).doClick();
        check(ratings.ratings().get("sample") == 0.5, "cancel preserves the rating");
        find(panel, "deleteRating", JButton.class).doClick();
        find(panel, "confirmDelete", JButton.class).doClick();
        check(!find(panel, "ratingOverlay", JPanel.class).isVisible(),
                "confirmed deletion closes the popup");
        check(!ratings.ratings().containsKey("sample"), "confirmed deletion removes the rating");
        check(results.getComponentCount() == 3, "deleted movie leaves the rated gallery");
        find(panel, "giveRecommendations", JButton.class).doClick();
        JPanel recommendations = find(panel, "recommendationResults", JPanel.class);
        boolean deletedMovieRecommended = false;
        for (Component recommendation : recommendations.getComponents()) {
            deletedMovieRecommended |= ((JButton) recommendation).getText().equals("Sample Movie");
        }
        check(deletedMovieRecommended, "deleted movie becomes eligible for recommendations");

        ((JButton) results.getComponent(0)).doClick();
        check(find(panel, "ratingDialogTitle", JLabel.class).getText().equals("Saved rating"),
                "missing catalog rating opens an editor");
        find(panel, "closeRating", JButton.class).doClick();
        search.setText("Sample");
        search.postActionEvent();
        check(results.getComponentCount() == 1, "search still finds unrated catalog movies");
        check(!find(panel, "ratingSortGroup", JPanel.class).isVisible(),
                "rating sort applies only to the rated gallery");
        ((JButton) results.getComponent(0)).doClick();
        check(!find(panel, "deleteRating", JButton.class).isVisible(),
                "unrated search result has no delete action");
        find(panel, "closeRating", JButton.class).doClick();
        search.setText("");
        check(results.getComponentCount() == 3, "clearing search restores rated movies");
        check(find(panel, "ratingSortGroup", JPanel.class).isVisible(),
                "rated gallery restores its sort control");
        ((JButton) results.getComponent(0)).doClick();
        find(panel, "deleteRating", JButton.class).doClick();
        find(panel, "confirmDelete", JButton.class).doClick();
        check(!ratings.ratings().containsKey("old-movie-id"),
                "rating with a missing catalog movie can be deleted");
        check(results.getComponentCount() == 2, "missing catalog card disappears after deletion");
    }

    /** Checks both tabs, runtime filtering, icon search, popup errors, and saving. */
    private static void exerciseGallery(MovieCatalog catalog, RatingStore ratings, String[] args) {
        MovieRecommenderPanel panel = new MovieRecommenderPanel(catalog, ratings);
        JTabbedPane tabs = find(panel, "movieTabs", JTabbedPane.class);
        check(tabs.getTabCount() == 2, "two tabs");
        check(tabs.getTitleAt(0).equals("Recommendations"), "recommendation tab");
        check(tabs.getTitleAt(1).equals("Rate movies"), "rating tab");

        JButton recommend = find(panel, "giveRecommendations", JButton.class);
        JPanel recommendations = find(panel, "recommendationResults", JPanel.class);
        recommend.doClick();
        check(recommendations.getComponentCount() == 4, "recommendation cards appear");
        check(recommendations.getComponent(0).getPreferredSize().height
                        > recommendations.getComponent(0).getPreferredSize().width,
                "recommendation card has portrait proportions");
        check(((JButton) recommendations.getComponent(0)).getAccessibleContext()
                        .getAccessibleName().contains("hr"),
                "runtime is shown in hours and minutes");

        JTextField search = find(panel, "movieSearch", JTextField.class);
        JPanel matches = find(panel, "searchResults", JPanel.class);
        tabs.setSelectedIndex(1);
        check(matches.getComponentCount() == 0, "new user has an empty rated gallery");
        check(find(panel, "searchStatus", JLabel.class).getText().contains("No ratings yet"),
                "empty gallery explains how to add a rating");
        search.setText("Sample");
        search.postActionEvent();
        check(matches.getComponentCount() == 1, "Enter searches movie titles");
        panel.setSize(panel.getPreferredSize());
        layoutChildren(panel);
        checkPosterClipping((JButton) matches.getComponent(0));
        ((JButton) matches.getComponent(0)).doClick();
        JPanel overlay = find(panel, "ratingOverlay", JPanel.class);
        check(overlay.isVisible(), "clicking a card opens the rating popup");

        JTextField personalRating = find(panel, "personalRating", JTextField.class);
        JButton save = find(panel, "saveRating", JButton.class);
        JLabel error = find(panel, "ratingStatus", JLabel.class);
        personalRating.setText("6");
        save.doClick();
        check(overlay.isVisible(), "invalid rating keeps popup open");
        check(error.getText().contains("couldn't be saved"), "popup explains save failure");
        check(ratings.ratings().isEmpty(), "invalid rating is not stored");
        if (args.length > 2) {
            renderPreview(panel, tabs, 1, Path.of(args[2]));
        }

        personalRating.setText("4.25");
        save.doClick();
        check(!overlay.isVisible(), "successful save closes popup");
        check(find(panel, "successToast", JComponent.class).isVisible(), "success message appears");
        check(ratings.ratings().get("sample") == 4.25, "valid rating is stored");
        check(recommendations.getComponentCount() == 0, "stale recommendations clear");
        ((JButton) matches.getComponent(0)).doClick();
        check(personalRating.getText().equals("4.25"), "saved rating is available for editing");
        find(panel, "closeRating", JButton.class).doClick();

        search.setText("Comedy");
        JButton searchIcon = find(panel, "searchButton", JButton.class);
        check(searchIcon.getText().isEmpty(), "search icon has no text button");
        searchIcon.doClick();
        check(matches.getComponentCount() == 1, "search icon button finds movies");
        check(((JButton) matches.getComponent(0)).getToolTipText().contains("Comedy Film"),
                "search displays the correct movie");

        tabs.setSelectedIndex(0);
        panel.setSize(panel.getPreferredSize());
        layoutChildren(panel);
        JButton ageSelector = find(panel, "certificateFilter", JButton.class);
        ageSelector.doClick();
        JPanel ageOverlay = find(panel, "ageRatingOverlay", JPanel.class);
        check(ageOverlay.isVisible(), "age rating menu opens");
        if (args.length > 4) {
            renderPreview(panel, tabs, 0, Path.of(args[4]));
        }
        find(panel, "ageOptionPG", JButton.class).doClick();
        check(!ageOverlay.isVisible(), "choosing an age rating closes the menu");
        check(ageSelector.getText().equals("PG"), "chosen age rating appears in the selector");
        JTextField hours = find(panel, "runtimeHours", JTextField.class);
        JTextField minutes = find(panel, "runtimeMinutes", JTextField.class);
        hours.setText("1");
        minutes.setText("29");
        recommend.doClick();
        check(recommendations.getComponentCount() == 0, "hour and minute limit excludes long movies");
        minutes.setText("30");
        recommend.doClick();
        check(recommendations.getComponentCount() == 1, "runtime and certificate limits both apply");
        check(((JButton) recommendations.getComponent(0)).getToolTipText().contains("Another Drama"),
                "rated movie is excluded");
        minutes.setText("60");
        recommend.doClick();
        check(find(panel, "recommendationStatus", JLabel.class).getText().contains("0–59"),
                "invalid minutes receive feedback");

        if (args.length > 0) {
            renderPreview(panel, tabs, 0, Path.of(args[0]));
        }
        if (args.length > 1) {
            tabs.setSelectedIndex(1);
            renderPreview(panel, tabs, 1, Path.of(args[1]));
        }
    }

    /** Checks that the placeholder icon cannot spill below a temporarily short poster. */
    private static void checkPosterClipping(JButton card) {
        card.setSize(210, 100);
        BufferedImage image = new BufferedImage(210, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.MAGENTA);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
            card.printAll(graphics);
        } finally {
            graphics.dispose();
        }
        // At this short height, the poster ends above y=14; an unclipped icon reaches this pixel.
        Color outsidePoster = new Color(image.getRGB(95, 14));
        check(outsidePoster.getRed() < 100 && outsidePoster.getGreen() < 110
                        && outsidePoster.getBlue() < 100,
                "poster icon stays inside its card during a short layout frame");
    }

    /** Confirms a real file write error keeps the rating editor open. */
    private static void exerciseSaveFailure(MovieCatalog catalog, RatingStore failingStore) {
        MovieRecommenderPanel panel = new MovieRecommenderPanel(catalog, failingStore);
        JTextField search = find(panel, "movieSearch", JTextField.class);
        search.setText("Sample");
        find(panel, "searchButton", JButton.class).doClick();
        JPanel matches = find(panel, "searchResults", JPanel.class);
        ((JButton) matches.getComponent(0)).doClick();
        find(panel, "personalRating", JTextField.class).setText("4");
        find(panel, "saveRating", JButton.class).doClick();
        check(find(panel, "ratingOverlay", JPanel.class).isVisible(),
                "file failure keeps popup open");
        check(find(panel, "ratingStatus", JLabel.class).getText().contains("couldn't be saved"),
                "file failure shows an error");
        check(failingStore.ratings().isEmpty(), "failed file write rolls back the rating");
    }

    /** Confirms a failed delete leaves the confirmation open and the rating intact. */
    private static void exerciseDeleteFailure(MovieCatalog catalog, RatingStore failingStore) {
        MovieRecommenderPanel panel = new MovieRecommenderPanel(catalog, failingStore);
        JPanel results = find(panel, "searchResults", JPanel.class);
        ((JButton) results.getComponent(0)).doClick();
        find(panel, "deleteRating", JButton.class).doClick();
        find(panel, "confirmDelete", JButton.class).doClick();
        check(find(panel, "ratingOverlay", JPanel.class).isVisible(),
                "delete write failure keeps the popup open");
        check(find(panel, "deleteStatus", JLabel.class).getText().contains("couldn't be deleted"),
                "delete write failure explains the problem");
        check(failingStore.ratings().get("sample") == 4.0,
                "failed delete leaves the original rating available");
    }

    /** Checks the gallery with the project's full catalog and ten-card result. */
    private static void exerciseFullCatalog(MovieCatalog catalog, RatingStore ratings, String[] args) {
        MovieRecommenderPanel panel = new MovieRecommenderPanel(catalog, ratings);
        find(panel, "giveRecommendations", JButton.class).doClick();
        JPanel results = find(panel, "recommendationResults", JPanel.class);
        check(results.getComponentCount() == 10, "full catalog displays ten recommendation cards");
        if (args.length > 3) {
            renderPreview(panel, find(panel, "movieTabs", JTabbedPane.class), 0, Path.of(args[3]));
        }
    }

    /** Saves an offscreen snapshot for visual inspection of a tested tab. */
    private static void renderPreview(MovieRecommenderPanel panel, JTabbedPane tabs,
                                      int tabIndex, Path destination) {
        tabs.setSelectedIndex(tabIndex);
        panel.setSize(panel.getPreferredSize());
        layoutChildren(panel);
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            panel.printAll(graphics);
            ImageIO.write(image, "png", destination.toFile());
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Could not render GUI preview", exception);
        } finally {
            graphics.dispose();
        }
    }

    /** Lays out nested Swing containers before offscreen rendering. */
    private static void layoutChildren(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) {
                layoutChildren(nested);
            }
        }
    }

    /** Finds a named control in the same component tree used by a person. */
    private static <T extends Component> T find(Component root, String name, Class<T> type) {
        if (name.equals(root.getName()) && type.isInstance(root)) {
            return type.cast(root);
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                try {
                    return find(child, name, type);
                } catch (AssertionError exception) {
                    // Continue with the next child until the named control is found.
                }
            }
        }
        throw new AssertionError("Missing control: " + name);
    }

    /** Creates one catalog entry with a controllable runtime for filtering. */
    private static Movie movie(String id, String title, String certificate, String genre,
                               double publicRating, int runtime) {
        return new Movie(id, title, "2024", "Test Director", certificate, runtime,
                List.of(genre), publicRating, 2000);
    }

    /** Fails a GUI scenario with its expected behavior in the message. */
    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
