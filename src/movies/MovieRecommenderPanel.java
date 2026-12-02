// This file contains AI-generated code.
package movies;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.nio.file.Path;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.imageio.ImageIO;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

/** Shows the personal movie catalog as poster cards in two desktop tabs. */
public final class MovieRecommenderPanel extends JLayeredPane {
    private static final Color BACKGROUND = new Color(0x182320);
    private static final Color SURFACE = new Color(0x293832);
    private static final Color TEXT = new Color(0xEAF2E9);
    private static final Color MUTED = new Color(0xAFC3B6);
    private static final Color LINE = new Color(0x44574B);
    private static final Color SOFT = new Color(0x344B3E);
    private static final Color ACCENT = new Color(0x247257);
    private static final Color ERROR = new Color(0xFF9DAA);

    private final MovieCatalog catalog;
    private final RatingStore ratingStore;
    private final Recommender recommender;
    private final PosterService posterService;
    private final JPanel content = new JPanel(new BorderLayout(0, 10));
    private final JPanel recommendationGrid = createGrid("recommendationResults");
    private final JPanel searchGrid = createGrid("searchResults");
    private final JTextField hoursField = new RoundedTextField(3);
    private final JTextField minutesField = new RoundedTextField(3);
    private static final String[] AGE_RATINGS = {"Any rating", "G", "PG", "PG-13", "R", "NC-17"};
    private final RoundedSelector certificateSelector = new RoundedSelector("Any rating");
    private final RoundedSelector sortSelector = new RoundedSelector("Highest first");
    private final JPanel selectorOverlay = new JPanel(null);
    private final RoundedPanel ageMenu = new RoundedPanel(SURFACE, LINE, 12);
    private final RoundedPanel sortMenu = new RoundedPanel(SURFACE, LINE, 12);
    private final JButton recommendButton = new RoundedButton("Give recommendations", true);
    private final JLabel recommendationStatus = statusLabel("Choose filters, then give recommendations.");
    private final JTextField searchField = new SearchTextField();
    private final JButton searchButton = new SearchIconButton();
    private final JLabel searchStatus = statusLabel(" ");
    private final JLabel ratingSectionTitle = new JLabel("Your rated movies");
    private final JPanel ratingSortGroup = transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    private final JPanel ratingOverlay = createOverlay();
    private final JLabel dialogTitle = new JLabel();
    private final JLabel ratingHint = smallLabel("Enter any number from 0 to 5 stars.");
    private final JTextField ratingField = new RoundedTextField(8);
    private final JButton saveRatingButton = new RoundedButton("Save rating", true);
    private final JButton deleteRatingButton = new RoundedButton("Delete rating", false);
    private final JButton confirmDeleteButton = new RoundedButton("Delete rating", true, new Color(0xA94F55));
    private final JTextArea deletePrompt = new JTextArea();
    private final JPanel dialogPages = transparent(new CardLayout());
    private final JLabel ratingStatus = statusLabel(" ");
    private final JLabel deleteStatus = statusLabel(" ");
    private final SuccessToast successToast = new SuccessToast();
    private String activeSearchQuery = "";
    private String selectedMovieId;
    private String selectedMovieTitle;
    private boolean selectedMovieMissing;
    private RoundedSelector activeSelector;

    /** Connects the existing catalog and rating store to the card-based interface. */
    public MovieRecommenderPanel(MovieCatalog catalog, RatingStore ratingStore) {
        this(catalog, ratingStore, new PosterService(Path.of("data"), ""));
    }

    /** Shares one background poster loader across both movie galleries. */
    MovieRecommenderPanel(MovieCatalog catalog, RatingStore ratingStore, PosterService posterService) {
        this.catalog = catalog;
        this.ratingStore = ratingStore;
        this.recommender = new Recommender(catalog);
        this.posterService = posterService;
        setPreferredSize(new Dimension(1024, 740));
        setBackground(BACKGROUND);

        content.setBackground(BACKGROUND);
        content.setBorder(BorderFactory.createEmptyBorder(18, 26, 18, 26));
        content.add(buildHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setName("movieTabs");
        tabs.setUI(new GalleryTabs());
        tabs.setBackground(BACKGROUND);
        tabs.setForeground(TEXT);
        tabs.addTab("Recommendations", buildRecommendationsTab());
        tabs.addTab("Rate movies", buildRatingTab());
        tabs.addChangeListener(event -> content.repaint());
        content.add(tabs, BorderLayout.CENTER);
        add(content, JLayeredPane.DEFAULT_LAYER);

        selectorOverlay.setName("ageRatingOverlay");
        selectorOverlay.setOpaque(false);
        selectorOverlay.addMouseListener(new MouseAdapter() {
            /** Dismisses the menu when the user clicks outside its choices. */
            @Override
            public void mousePressed(MouseEvent event) {
                closeSelectorMenu();
            }
        });
        selectorOverlay.add(buildAgeMenu());
        selectorOverlay.add(buildSortMenu());
        selectorOverlay.setVisible(false);
        add(selectorOverlay, JLayeredPane.PALETTE_LAYER);
        selectorOverlay.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke("ESCAPE"), "closeSelectorMenu");
        selectorOverlay.getActionMap().put("closeSelectorMenu", new AbstractAction() {
            /** Lets keyboard users dismiss the selector menu. */
            @Override
            public void actionPerformed(ActionEvent event) {
                closeSelectorMenu();
            }
        });

        ratingOverlay.add(buildRatingDialog());
        ratingOverlay.setVisible(false);
        add(ratingOverlay, JLayeredPane.MODAL_LAYER);
        ratingOverlay.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke("ESCAPE"), "closeRating");
        ratingOverlay.getActionMap().put("closeRating", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                ratingOverlay.setVisible(false);
            }
        });
        refreshRatingGrid();
    }

    /** Keeps the content and overlays aligned with the window and selector. */
    @Override
    public void doLayout() {
        content.setBounds(0, 0, getWidth(), getHeight());
        selectorOverlay.setBounds(0, 0, getWidth(), getHeight());
        if (selectorOverlay.isVisible()) {
            if (ageMenu.isVisible()) {
                positionMenu(certificateSelector, ageMenu, AGE_RATINGS.length);
            } else {
                positionMenu(sortSelector, sortMenu, 2);
            }
        }
        ratingOverlay.setBounds(0, 0, getWidth(), getHeight());
    }

    /** Adds the movie brand, poster credits, and temporary success message. */
    private JPanel buildHeader() {
        JPanel header = transparent(new BorderLayout());
        JPanel brand = transparent(new FlowLayout(FlowLayout.LEFT, 9, 0));
        RoundedPanel mark = new RoundedPanel(ACCENT, ACCENT, 10);
        mark.setLayout(new BorderLayout());
        mark.setPreferredSize(new Dimension(32, 32));
        JLabel star = new JLabel("✦", SwingConstants.CENTER);
        star.setFont(star.getFont().deriveFont(Font.BOLD, 22f));
        star.setForeground(Color.WHITE);
        mark.add(star);
        JLabel title = new JLabel("Movie Night");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 19f));
        title.setForeground(TEXT);
        brand.add(mark);
        brand.add(title);
        header.add(brand, BorderLayout.WEST);

        JPanel toastSpace = transparent(new BorderLayout());
        toastSpace.setPreferredSize(new Dimension(125, 38));
        successToast.setName("successToast");
        toastSpace.add(successToast);
        JButton credits = new RoundedButton("Credits", false);
        credits.setName("posterCredits");
        credits.setPreferredSize(new Dimension(82, 34));
        credits.setToolTipText("Poster setup and credits");
        credits.addActionListener(event -> showCredits());
        JPanel right = transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.add(credits);
        right.add(toastSpace);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    /** Displays TMDB's approved logo and required poster attribution. */
    private void showCredits() {
        JPanel credits = new JPanel(new BorderLayout(0, 12));
        try {
            BufferedImage logo = ImageIO.read(Path.of("assets", "tmdb-logo.png").toFile());
            if (logo != null) {
                JLabel logoLabel = new JLabel(new ImageIcon(
                        logo.getScaledInstance(110, 79, Image.SCALE_SMOOTH)));
                credits.add(logoLabel, BorderLayout.NORTH);
            }
        } catch (IOException ignored) {
            // The notice remains readable if an installed copy lacks the logo asset.
        }
        JTextArea notice = new JTextArea("Posters provided by TMDB.\n"
                + "This product uses the TMDB API but is not endorsed or certified by TMDB.\n"
                + "https://www.themoviedb.org"
                + (posterService.hasAccessToken() ? "" : "\n\nTo download posters, add "
                + "TMDB_READ_ACCESS_TOKEN to .env or set it in PowerShell, then restart."));
        notice.setEditable(false);
        notice.setLineWrap(true);
        notice.setWrapStyleWord(true);
        notice.setBackground(credits.getBackground());
        notice.setPreferredSize(new Dimension(340, posterService.hasAccessToken() ? 80 : 140));
        credits.add(notice, BorderLayout.CENTER);
        JOptionPane.showMessageDialog(this, credits, "Credits", JOptionPane.PLAIN_MESSAGE);
    }

    /** Creates the recommended movie grid and its optional runtime and age limits. */
    private JPanel buildRecommendationsTab() {
        JPanel tab = transparent(new BorderLayout(0, 14));
        tab.setBorder(BorderFactory.createEmptyBorder(18, 0, 0, 0));
        JPanel top = transparent(new BorderLayout(0, 15));
        JPanel introAndFilters = transparent(new BorderLayout(0, 18));
        introAndFilters.add(heading("Find your next movie",
                "Picks shaped by the movies you’ve rated."), BorderLayout.NORTH);

        JPanel filters = transparent(new FlowLayout(FlowLayout.LEFT, 12, 0));
        JPanel runtime = transparent(new BorderLayout(0, 3));
        runtime.add(smallLabel("Maximum runtime"), BorderLayout.NORTH);
        JPanel runtimeFields = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        hoursField.setName("runtimeHours");
        minutesField.setName("runtimeMinutes");
        hoursField.setPreferredSize(new Dimension(80, 44));
        minutesField.setPreferredSize(new Dimension(80, 44));
        runtimeFields.add(labeledField("Hours", hoursField));
        runtimeFields.add(labeledField("Minutes", minutesField));
        runtime.add(runtimeFields, BorderLayout.CENTER);
        filters.add(runtime);

        certificateSelector.setName("certificateFilter");
        certificateSelector.setPreferredSize(new Dimension(150, 44));
        certificateSelector.setToolTipText("Show movies at or below this US age rating");
        certificateSelector.addActionListener(event -> {
            if (selectorOverlay.isVisible()) {
                closeSelectorMenu();
            } else {
                showAgeMenu();
            }
        });
        JPanel ageGroup = labeledField("Age rating", certificateSelector);
        ageGroup.setBorder(BorderFactory.createEmptyBorder(17, 0, 0, 0));
        filters.add(ageGroup);

        recommendButton.setName("giveRecommendations");
        recommendButton.setPreferredSize(new Dimension(205, 48));
        recommendButton.addActionListener(event -> showRecommendations());
        JPanel actionGroup = transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actionGroup.setBorder(BorderFactory.createEmptyBorder(29, 0, 0, 0));
        actionGroup.add(recommendButton);
        filters.add(actionGroup);
        introAndFilters.add(filters, BorderLayout.CENTER);
        top.add(introAndFilters, BorderLayout.NORTH);
        recommendationStatus.setName("recommendationStatus");
        top.add(sectionHeader("Recommended for you", recommendationStatus), BorderLayout.SOUTH);
        tab.add(top, BorderLayout.NORTH);
        tab.add(gridScrollPane(recommendationGrid), BorderLayout.CENTER);
        return tab;
    }

    /** Builds rating choices without the native dropdown's square background. */
    private RoundedPanel buildAgeMenu() {
        ageMenu.setName("ageRatingMenu");
        ageMenu.setLayout(new GridLayout(AGE_RATINGS.length, 1));
        ageMenu.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        for (String rating : AGE_RATINGS) {
            AgeMenuOption option = new AgeMenuOption(rating);
            option.setName("ageOption" + rating.replaceAll("[^A-Za-z0-9]", ""));
            option.addActionListener(event -> {
                certificateSelector.setSelectedValue(rating);
                closeSelectorMenu();
            });
            ageMenu.add(option);
        }
        return ageMenu;
    }

    /** Builds the two personal-rating sort choices in the shared menu layer. */
    private RoundedPanel buildSortMenu() {
        sortMenu.setName("ratingSortMenu");
        sortMenu.setLayout(new GridLayout(2, 1));
        sortMenu.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        for (String direction : List.of("Highest first", "Lowest first")) {
            JButton option = new RoundedButton(direction, false);
            option.setName(direction.equals("Highest first") ? "sortHighest" : "sortLowest");
            option.addActionListener(event -> {
                sortSelector.setSelectedValue(direction);
                closeSelectorMenu();
                refreshRatingGrid();
            });
            sortMenu.add(option);
        }
        sortMenu.setVisible(false);
        return sortMenu;
    }

    /** Opens the rounded age menu above the movie grid. */
    private void showAgeMenu() {
        activeSelector = certificateSelector;
        sortMenu.setVisible(false);
        ageMenu.setVisible(true);
        positionMenu(certificateSelector, ageMenu, AGE_RATINGS.length);
        selectorOverlay.setVisible(true);
        selectorOverlay.repaint();
    }

    /** Opens the personal-rating sort menu above the movie grid. */
    private void showSortMenu() {
        activeSelector = sortSelector;
        ageMenu.setVisible(false);
        sortMenu.setVisible(true);
        positionMenu(sortSelector, sortMenu, 2);
        selectorOverlay.setVisible(true);
        selectorOverlay.repaint();
    }

    /** Aligns a rounded menu with its selector when the window changes size. */
    private void positionMenu(RoundedSelector selector, RoundedPanel menu, int optionCount) {
        Point location = SwingUtilities.convertPoint(selector, 0, selector.getHeight() + 5, this);
        int menuHeight = optionCount * 36 + 10;
        if (location.y + menuHeight > getHeight()) {
            location = SwingUtilities.convertPoint(selector, 0, -menuHeight - 5, this);
        }
        menu.setBounds(location.x, location.y, selector.getWidth(), menuHeight);
    }

    /** Hides either menu and restores focus to the selector that opened it. */
    private void closeSelectorMenu() {
        selectorOverlay.setVisible(false);
        if (activeSelector != null) {
            activeSelector.requestFocusInWindow();
        }
    }

    /** Places the rated gallery, search, and personal-rating sort in one tab. */
    private JPanel buildRatingTab() {
        JPanel tab = transparent(new BorderLayout(0, 14));
        tab.setBorder(BorderFactory.createEmptyBorder(18, 0, 0, 0));
        JPanel top = transparent(new BorderLayout(0, 20));
        JPanel introAndSearch = transparent(new BorderLayout(0, 20));
        introAndSearch.add(heading("Rate what you’ve watched",
                "Your ratings are here when you want to change them."), BorderLayout.NORTH);

        RoundedPanel searchBar = new RoundedPanel(SURFACE, LINE, 24);
        searchBar.setLayout(new BorderLayout(0, 0));
        searchBar.setPreferredSize(new Dimension(440, 46));
        searchBar.setMaximumSize(new Dimension(440, 46));
        searchButton.setName("searchButton");
        searchButton.setToolTipText("Search movies");
        searchButton.getAccessibleContext().setAccessibleName("Search movies");
        searchButton.addActionListener(event -> searchMovies());
        searchBar.add(searchButton, BorderLayout.WEST);
        searchField.setName("movieSearch");
        searchField.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 14));
        searchField.setOpaque(false);
        searchField.setForeground(TEXT);
        searchField.setCaretColor(TEXT);
        searchField.setSelectionColor(ACCENT);
        searchField.setSelectedTextColor(Color.WHITE);
        searchField.setFont(searchField.getFont().deriveFont(15f));
        searchField.setToolTipText("Type a movie title and press Enter or the search icon");
        searchField.getAccessibleContext().setAccessibleName("Search movie titles");
        searchField.addActionListener(event -> searchMovies());
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            /** Restores rated movies as soon as a search is cleared. */
            private void restoreWhenBlank() {
                if (searchField.getText().isBlank() && !activeSearchQuery.isEmpty()) {
                    activeSearchQuery = "";
                    refreshRatingGrid();
                }
            }

            @Override
            public void insertUpdate(DocumentEvent event) {
                restoreWhenBlank();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                restoreWhenBlank();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                restoreWhenBlank();
            }
        });
        searchBar.add(searchField, BorderLayout.CENTER);
        JPanel searchRow = transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        searchRow.add(searchBar);
        introAndSearch.add(searchRow, BorderLayout.CENTER);
        top.add(introAndSearch, BorderLayout.NORTH);
        searchStatus.setName("searchStatus");
        ratingSectionTitle.setName("ratingSectionTitle");
        ratingSectionTitle.setFont(ratingSectionTitle.getFont().deriveFont(Font.BOLD, 15f));
        ratingSectionTitle.setForeground(TEXT);
        JPanel ratingHeader = transparent(new BorderLayout(12, 0));
        JPanel resultSummary = transparent(new FlowLayout(FlowLayout.LEFT, 12, 8));
        resultSummary.add(ratingSectionTitle);
        resultSummary.add(searchStatus);
        ratingHeader.add(resultSummary, BorderLayout.WEST);
        sortSelector.setName("ratingSort");
        ratingSortGroup.setName("ratingSortGroup");
        sortSelector.setPreferredSize(new Dimension(175, 38));
        sortSelector.setToolTipText("Sort rated movies by your star rating");
        sortSelector.addActionListener(event -> {
            if (selectorOverlay.isVisible()) {
                closeSelectorMenu();
            } else {
                showSortMenu();
            }
        });
        ratingSortGroup.add(smallLabel("Sort by your rating"));
        ratingSortGroup.add(sortSelector);
        ratingHeader.add(ratingSortGroup, BorderLayout.EAST);
        top.add(ratingHeader, BorderLayout.SOUTH);
        tab.add(top, BorderLayout.NORTH);
        tab.add(gridScrollPane(searchGrid), BorderLayout.CENTER);
        return tab;
    }

    /** Builds the rating editor and its in-place delete confirmation. */
    private JPanel buildRatingDialog() {
        RoundedPanel dialog = new RoundedPanel(SURFACE, LINE, 20);
        dialog.setLayout(new BoxLayout(dialog, BoxLayout.Y_AXIS));
        dialog.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        dialog.setPreferredSize(new Dimension(390, 300));
        dialog.setName("ratingDialog");

        JPanel titleRow = transparent(new BorderLayout());
        dialogTitle.setName("ratingDialogTitle");
        dialogTitle.setForeground(TEXT);
        dialogTitle.setFont(dialogTitle.getFont().deriveFont(Font.BOLD, 23f));
        titleRow.add(dialogTitle, BorderLayout.CENTER);
        JButton close = new JButton("✕");
        close.setName("closeRating");
        close.setToolTipText("Close rating window");
        close.setBorderPainted(false);
        close.setContentAreaFilled(false);
        close.setForeground(MUTED);
        close.addActionListener(event -> ratingOverlay.setVisible(false));
        titleRow.add(close, BorderLayout.EAST);
        dialog.add(titleRow);
        dialog.add(Box.createVerticalStrut(7));

        JPanel editorPage = transparent(new BorderLayout());
        editorPage.setLayout(new BoxLayout(editorPage, BoxLayout.Y_AXIS));
        JPanel hintRow = transparent(new BorderLayout());
        hintRow.add(ratingHint, BorderLayout.WEST);
        hintRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        editorPage.add(hintRow);
        editorPage.add(Box.createVerticalStrut(20));

        ratingField.setName("personalRating");
        ratingField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        ratingField.addActionListener(event -> saveRating());
        JPanel field = labeledField("Your star rating", ratingField);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 67));
        editorPage.add(field);
        editorPage.add(Box.createVerticalStrut(14));
        saveRatingButton.setName("saveRating");
        saveRatingButton.addActionListener(event -> saveRating());
        deleteRatingButton.setName("deleteRating");
        deleteRatingButton.addActionListener(event -> showDeleteConfirmation());
        JPanel saveRow = transparent(new BorderLayout(10, 0));
        saveRow.add(saveRatingButton, BorderLayout.CENTER);
        saveRow.add(deleteRatingButton, BorderLayout.EAST);
        saveRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        editorPage.add(saveRow);
        ratingStatus.setName("ratingStatus");
        ratingStatus.setForeground(ERROR);
        editorPage.add(Box.createVerticalStrut(10));
        JPanel statusRow = transparent(new BorderLayout());
        statusRow.add(ratingStatus, BorderLayout.WEST);
        statusRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        editorPage.add(statusRow);
        dialogPages.add(editorPage, "editor");

        JPanel confirmationPage = transparent(new BorderLayout());
        confirmationPage.setLayout(new BoxLayout(confirmationPage, BoxLayout.Y_AXIS));
        deletePrompt.setName("deletePrompt");
        deletePrompt.setEditable(false);
        deletePrompt.setOpaque(false);
        deletePrompt.setForeground(TEXT);
        deletePrompt.setFont(deletePrompt.getFont().deriveFont(15f));
        deletePrompt.setLineWrap(true);
        deletePrompt.setWrapStyleWord(true);
        deletePrompt.setPreferredSize(new Dimension(340, 60));
        deletePrompt.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        confirmationPage.add(deletePrompt);
        confirmationPage.add(Box.createVerticalStrut(20));
        JPanel confirmationButtons = transparent(new GridLayout(1, 2, 10, 0));
        JButton cancelDelete = new RoundedButton("Cancel", false);
        cancelDelete.setName("cancelDelete");
        cancelDelete.addActionListener(event -> showEditorPage());
        confirmationButtons.add(cancelDelete);
        confirmDeleteButton.setName("confirmDelete");
        confirmDeleteButton.addActionListener(event -> deleteRating());
        confirmationButtons.add(confirmDeleteButton);
        confirmationButtons.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        confirmationPage.add(confirmationButtons);
        deleteStatus.setName("deleteStatus");
        deleteStatus.setForeground(ERROR);
        confirmationPage.add(Box.createVerticalStrut(10));
        confirmationPage.add(deleteStatus);
        dialogPages.add(confirmationPage, "confirm");
        dialog.add(dialogPages);
        return dialog;
    }

    /** Applies the entered title search, or returns to rated movies when blank. */
    private void searchMovies() {
        activeSearchQuery = searchField.getText().trim();
        refreshRatingGrid();
    }

    /** Shows every rated movie or up to twenty catalog search matches. */
    private void refreshRatingGrid() {
        searchGrid.removeAll();
        Map<String, Double> ratings = ratingStore.ratings();
        if (activeSearchQuery.isEmpty()) {
            ratingSectionTitle.setText("Your rated movies");
            ratingSortGroup.setVisible(true);
            List<Map.Entry<String, Double>> entries = new ArrayList<>(ratings.entrySet());
            entries.sort((left, right) -> compareRatedMovies(left, right));
            for (Map.Entry<String, Double> entry : entries) {
                Movie movie = catalog.get(entry.getKey());
                if (movie == null) {
                    JButton card = new MissingRatingCard(entry.getKey(), entry.getValue());
                    card.addActionListener(event -> openMissingRating(entry.getKey()));
                    searchGrid.add(card);
                } else {
                    MovieCard card = new MovieCard(movie, entry.getValue(), true, posterService);
                    card.addActionListener(event -> openRating(movie));
                    searchGrid.add(card);
                }
            }
            setStatus(searchStatus, entries.isEmpty()
                    ? "No ratings yet. Search for a movie to add one."
                    : entries.size() + (entries.size() == 1 ? " movie" : " movies"), false);
        } else {
            ratingSectionTitle.setText("Search results");
            ratingSortGroup.setVisible(false);
            List<Movie> matches = catalog.search(activeSearchQuery, 20);
            for (Movie movie : matches) {
                MovieCard card = new MovieCard(movie, ratings.get(movie.id()), true, posterService);
                card.addActionListener(event -> openRating(movie));
                searchGrid.add(card);
            }
            setStatus(searchStatus, matches.isEmpty() ? "No matching movies were found."
                    : "Showing " + matches.size() + " matches.", matches.isEmpty());
        }
        ratingSortGroup.revalidate();
        refreshGrid(searchGrid);
    }

    /** Orders rated movies by personal stars, using title and ID for stable ties. */
    private int compareRatedMovies(Map.Entry<String, Double> left, Map.Entry<String, Double> right) {
        int ratingOrder = Double.compare(left.getValue(), right.getValue());
        if (sortSelector.getSelectedValue().equals("Highest first")) {
            ratingOrder = -ratingOrder;
        }
        if (ratingOrder != 0) {
            return ratingOrder;
        }
        Movie leftMovie = catalog.get(left.getKey());
        Movie rightMovie = catalog.get(right.getKey());
        String leftTitle = leftMovie == null ? left.getKey() : leftMovie.title();
        String rightTitle = rightMovie == null ? right.getKey() : rightMovie.title();
        int titleOrder = String.CASE_INSENSITIVE_ORDER.compare(leftTitle, rightTitle);
        return titleOrder != 0 ? titleOrder : left.getKey().compareTo(right.getKey());
    }

    /** Opens a catalog movie with any saved rating ready to edit. */
    private void openRating(Movie movie) {
        openRating(movie.id(), movie.title(), false);
    }

    /** Keeps a rating with a missing catalog ID editable and deletable. */
    private void openMissingRating(String movieId) {
        openRating(movieId, movieId, true);
    }

    /** Loads the selected rating and resets both popup pages. */
    private void openRating(String movieId, String movieTitle, boolean missingFromCatalog) {
        successToast.hideSuccess();
        selectedMovieId = movieId;
        selectedMovieTitle = movieTitle;
        selectedMovieMissing = missingFromCatalog;
        Double previous = ratingStore.ratings().get(movieId);
        ratingField.setText(previous == null ? "" : previous.toString());
        deleteRatingButton.setVisible(previous != null);
        showEditorPage();
        ratingHint.setText(missingFromCatalog ? "Missing from catalog: " + movieId
                : "Enter any number from 0 to 5 stars.");
        ratingStatus.setText(" ");
        ratingStatus.setToolTipText(null);
        ratingOverlay.setVisible(true);
        ratingOverlay.revalidate();
        ratingOverlay.repaint();
        SwingUtilities.invokeLater(ratingField::requestFocusInWindow);
    }

    /** Returns from delete confirmation without changing the rating. */
    private void showEditorPage() {
        dialogTitle.setText(selectedMovieMissing ? "Saved rating" : "Rate " + selectedMovieTitle);
        ((CardLayout) dialogPages.getLayout()).show(dialogPages, "editor");
    }

    /** Requests confirmation before removing a saved rating. */
    private void showDeleteConfirmation() {
        if (selectedMovieId == null || !ratingStore.ratings().containsKey(selectedMovieId)) {
            return;
        }
        dialogTitle.setText("Delete rating?");
        deletePrompt.setText("Delete your rating for "
                + (selectedMovieMissing ? "catalog ID " : "") + selectedMovieTitle + "?");
        deleteStatus.setText(" ");
        deleteStatus.setToolTipText(null);
        ((CardLayout) dialogPages.getLayout()).show(dialogPages, "confirm");
    }

    /** Removes the rating only after confirmation and reports write failures in place. */
    private void deleteRating() {
        if (selectedMovieId == null) {
            return;
        }
        try {
            if (!ratingStore.delete(selectedMovieId)) {
                deleteStatus.setText("Rating could not be found. Please reopen this movie.");
                return;
            }
        } catch (IOException exception) {
            deleteStatus.setText("Rating couldn't be deleted. Please try again.");
            deleteStatus.setToolTipText(exception.getMessage());
            return;
        }
        finishRatingChange();
    }

    /** Saves a rating, keeping the popup open and explaining any failure. */
    private void saveRating() {
        if (selectedMovieId == null) {
            return;
        }
        double stars;
        try {
            stars = Double.parseDouble(ratingField.getText().trim());
            ratingStore.rate(selectedMovieId, stars);
        } catch (IllegalArgumentException exception) {
            ratingStatus.setText("<html>Rating couldn't be saved.<br>Enter a number from 0 to 5.</html>");
            ratingStatus.setToolTipText(null);
            return;
        } catch (IOException exception) {
            ratingStatus.setText("Rating couldn't be saved. Please try again.");
            ratingStatus.setToolTipText(exception.getMessage());
            return;
        }
        finishRatingChange();
    }

    /** Refreshes both galleries after a saved edit or deletion. */
    private void finishRatingChange() {
        ratingOverlay.setVisible(false);
        recommendationGrid.removeAll();
        refreshGrid(recommendationGrid);
        setStatus(recommendationStatus, "Ratings changed. Give recommendations to refresh.", false);
        refreshRatingGrid();
        successToast.showSuccess();
    }

    /** Applies optional limits and displays ten new recommendation cards. */
    private void showRecommendations() {
        Integer maximumRuntime;
        try {
            maximumRuntime = parseRuntimeLimit();
        } catch (IllegalArgumentException exception) {
            setStatus(recommendationStatus, exception.getMessage(), true);
            return;
        }
        String certificate = certificateSelector.getSelectedValue();
        String maximumCertificate = "Any rating".equals(certificate) ? null : certificate;
        Map<String, Double> ratings = ratingStore.ratings();
        List<Recommender.Result> results = recommender.recommend(
                ratings, maximumRuntime, maximumCertificate, 10);
        recommendationGrid.removeAll();
        for (int index = 0; index < results.size(); index++) {
            Movie movie = results.get(index).movie();
            MovieCard card = new MovieCard(movie, null, false, posterService);
            card.setName("recommendationCard" + index);
            card.addActionListener(event -> openRating(movie));
            recommendationGrid.add(card);
        }
        refreshGrid(recommendationGrid);
        if (results.isEmpty()) {
            setStatus(recommendationStatus, "No unwatched movies meet these limits.", true);
        } else if (ratings.isEmpty()) {
            setStatus(recommendationStatus, "Starter picks across genres. Rate movies to personalize.", false);
        } else if (maximumCertificate != null) {
            setStatus(recommendationStatus, "Showing " + results.size()
                    + " movies. Unknown US certificates are excluded.", false);
        } else {
            setStatus(recommendationStatus, "Showing " + results.size() + " recommendations.", false);
        }
    }

    /** Converts optional hour and minute entries to the recommender's minute limit. */
    private Integer parseRuntimeLimit() {
        String hoursText = hoursField.getText().trim();
        String minutesText = minutesField.getText().trim();
        if (hoursText.isEmpty() && minutesText.isEmpty()) {
            return null;
        }
        try {
            int hours = hoursText.isEmpty() ? 0 : Integer.parseInt(hoursText);
            int minutes = minutesText.isEmpty() ? 0 : Integer.parseInt(minutesText);
            if (hours < 0 || hours > 1000 || minutes < 0 || minutes > 59
                    || (hours == 0 && minutes == 0)) {
                throw new NumberFormatException();
            }
            return hours * 60 + minutes;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Enter a positive runtime with 0–59 minutes.", exception);
        }
    }

    /** Creates a four-column grid whose cards scroll when results exceed the window. */
    private static JPanel createGrid(String name) {
        JPanel grid = transparent(new GridLayout(0, 4, 14, 14));
        grid.setName(name);
        grid.setBorder(BorderFactory.createEmptyBorder(4, 0, 12, 0));
        return grid;
    }

    /** Clears the viewport on each scroll so tab changes cannot leave poster trails. */
    private static JScrollPane gridScrollPane(JPanel grid) {
        JPanel topAligned = new JPanel(new BorderLayout());
        // An opaque view clears old card pixels when the viewport changes position.
        topAligned.setBackground(BACKGROUND);
        topAligned.add(grid, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(topAligned);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(BACKGROUND);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        scroll.getVerticalScrollBar().setUI(new GalleryScrollBarUI());
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        return scroll;
    }

    /** Shows the page title and its one-line explanation. */
    private static JPanel heading(String title, String description) {
        JPanel panel = transparent(new BorderLayout(0, 4));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 24f));
        heading.setForeground(TEXT);
        panel.add(heading, BorderLayout.NORTH);
        JLabel subtitle = smallLabel(description);
        panel.add(subtitle, BorderLayout.SOUTH);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
        return panel;
    }

    /** Places a section name beside its changing result message. */
    private static JPanel sectionHeader(String title, JLabel status) {
        JPanel panel = transparent(new BorderLayout(12, 0));
        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
        heading.setForeground(TEXT);
        panel.add(heading, BorderLayout.WEST);
        panel.add(status, BorderLayout.EAST);
        return panel;
    }

    /** Stacks a visible label above one input control. */
    private static JPanel labeledField(String label, JComponent control) {
        JPanel panel = transparent(new BorderLayout(0, 5));
        panel.add(smallLabel(label), BorderLayout.NORTH);
        panel.add(control, BorderLayout.CENTER);
        return panel;
    }

    /** Creates a muted line of helper text. */
    private static JLabel smallLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(MUTED);
        label.setFont(label.getFont().deriveFont(12f));
        return label;
    }

    /** Creates a status label that can distinguish errors from normal feedback. */
    private static JLabel statusLabel(String text) {
        JLabel label = smallLabel(text);
        return label;
    }

    /** Applies a short status message and its error color. */
    private static void setStatus(JLabel label, String message, boolean error) {
        label.setForeground(error ? ERROR : MUTED);
        label.setText(message);
    }

    /** Creates a page panel with no opaque rectangle over the window color. */
    private static JPanel transparent(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    /** Creates an unfilled vertical stack for headings and form controls. */
    private static JPanel verticalPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    /** Makes newly added cards visible in their scrollable grid. */
    private static void refreshGrid(JPanel grid) {
        grid.revalidate();
        grid.repaint();
    }

    /** Displays the editor above a dimmed copy of the current tab. */
    private static JPanel createOverlay() {
        JPanel overlay = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D canvas = (Graphics2D) graphics.create();
                canvas.setColor(new Color(TEXT.getRed(), TEXT.getGreen(), TEXT.getBlue(), 89));
                canvas.fillRect(0, 0, getWidth(), getHeight());
                canvas.dispose();
            }
        };
        overlay.setOpaque(false);
        overlay.setName("ratingOverlay");
        return overlay;
    }

    /** Displays catalog runtimes in the requested hour-and-minute form. */
    private static String runtimeText(int totalMinutes) {
        return totalMinutes / 60 + " hr " + totalMinutes % 60 + " min";
    }

    /** Fits one catalog line within a card while preserving its full tooltip text. */
    private static String fitText(String value, FontMetrics metrics, int availableWidth) {
        if (metrics.stringWidth(value) <= availableWidth) {
            return value;
        }
        String ending = "…";
        int end = value.length();
        while (end > 0 && metrics.stringWidth(value.substring(0, end) + ending) > availableWidth) {
            end--;
        }
        return value.substring(0, end) + ending;
    }

    /** Keeps a saved rating manageable when its movie is absent from the catalog. */
    private static final class MissingRatingCard extends JButton {
        private final String movieId;
        private final double personalRating;

        private MissingRatingCard(String movieId, double personalRating) {
            super("Missing from catalog: " + movieId);
            this.movieId = movieId;
            this.personalRating = personalRating;
            setName("missingRatingCard");
            setPreferredSize(new Dimension(210, 370));
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(getText() + " | Your rating: " + personalRating + "/5");
        }

        /** Shows the missing ID and saved stars within the same card outline. */
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setColor(SURFACE);
            canvas.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 32, 32);
            canvas.setColor(hasFocus() ? ACCENT : LINE);
            canvas.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 32, 32);
            canvas.setColor(TEXT);
            canvas.setFont(getFont().deriveFont(Font.BOLD, 14f));
            canvas.drawString("Missing from catalog", 15, 34);
            canvas.setFont(getFont().deriveFont(12f));
            canvas.setColor(MUTED);
            canvas.drawString(fitText("Movie ID: " + movieId, canvas.getFontMetrics(),
                    getWidth() - 30), 15, 58);
            canvas.setColor(ACCENT);
            canvas.drawString("Your rating: " + personalRating + "/5", 15, 84);
            canvas.setColor(MUTED);
            canvas.drawString("Select to edit or delete", 15, 114);
            canvas.dispose();
        }
    }

    /** Paints a movie as one keyboard-accessible card with the preview's poster proportions. */
    private static final class MovieCard extends JButton {
        private final Movie movie;
        private final Double personalRating;
        private final boolean outlined;
        private BufferedImage poster;

        /** Keeps the whole poster card clickable while preserving full metadata for assistive tools. */
        private MovieCard(Movie movie, Double personalRating, boolean outlined, PosterService posterService) {
            super(movie.title());
            this.movie = movie;
            this.personalRating = personalRating;
            this.outlined = outlined;
            setName("movieCard");
            setPreferredSize(new Dimension(210, 370));
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            String certificate = movie.certificate().isBlank() ? "Unknown" : movie.certificate();
            String details = movie.title() + " | " + certificate + " | "
                    + String.join(" · ", movie.genres()) + " | " + runtimeText(movie.runtimeMinutes());
            if (personalRating != null) {
                details += " | Your rating: " + personalRating + "/5";
            }
            setToolTipText(details);
            getAccessibleContext().setAccessibleName(details);
            posterService.request(movie, image -> {
                poster = image;
                repaint();
            });
        }

        /** Draws the preview's unframed recommendation or framed search-result layout. */
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int inset = outlined ? 8 : 0;
            if (outlined) {
                canvas.setColor(SURFACE);
                canvas.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 32, 32);
                canvas.setColor(getModel().isRollover() || hasFocus() ? ACCENT : LINE);
                canvas.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 32, 32);
            }
            int posterWidth = getWidth() - inset * 2;
            int posterHeight = Math.min(Math.round(posterWidth * 7f / 6f), getHeight() - inset - 86);
            paintPoster(canvas, inset, inset, posterWidth, posterHeight);
            if (!outlined && hasFocus()) {
                canvas.setColor(ACCENT);
                canvas.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 32, 32);
            }

            int textX = inset + 2;
            int textWidth = posterWidth - 4;
            int titleBaseline = inset + posterHeight + 20;
            canvas.setColor(TEXT);
            canvas.setFont(getFont().deriveFont(Font.BOLD, 14f));
            canvas.drawString(fitText(movie.title(), canvas.getFontMetrics(), textWidth),
                    textX, titleBaseline);

            int metadataBaseline = titleBaseline + 20;
            String certificate = movie.certificate().isBlank() ? "Unknown" : movie.certificate();
            canvas.setFont(getFont().deriveFont(Font.BOLD, 11f));
            FontMetrics badgeMetrics = canvas.getFontMetrics();
            String badge = fitText(certificate, badgeMetrics, 95);
            int badgeWidth = badgeMetrics.stringWidth(badge) + 12;
            canvas.setColor(LINE);
            canvas.drawRoundRect(textX, metadataBaseline - 12, badgeWidth, 16, 5, 5);
            canvas.setColor(TEXT);
            canvas.drawString(badge, textX + 6, metadataBaseline);

            int genreX = textX + badgeWidth + 8;
            canvas.setFont(getFont().deriveFont(12f));
            canvas.setColor(MUTED);
            String genres = String.join(" · ", movie.genres());
            canvas.drawString(fitText(genres, canvas.getFontMetrics(),
                    Math.max(0, textWidth - badgeWidth - 8)), genreX, metadataBaseline);
            canvas.drawString(runtimeText(movie.runtimeMinutes()),
                    textX, metadataBaseline + 19);
            if (personalRating != null) {
                canvas.setColor(ACCENT);
                canvas.drawString("Your rating: " + personalRating + "/5",
                        textX, metadataBaseline + 37);
            }
            canvas.dispose();
        }

        /** Clips the actual image or placeholder to the rounded poster and viewport. */
        private void paintPoster(Graphics2D canvas, int x, int y, int width, int height) {
            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(
                    x, y, width - 1, height - 1, 26, 26);
            // Intersect with the viewport clip; replacing it lets scrolled posters paint over headers.
            Shape previousClip = canvas.getClip();
            canvas.clip(shape);
            canvas.setPaint(new GradientPaint(x, y, SOFT, x + width, y + height, SURFACE));
            canvas.fill(shape);
            if (poster != null) {
                // Fill the card without stretching the movie's original artwork.
                double sourceWidth = poster.getWidth();
                double sourceHeight = poster.getHeight();
                double sourceAspect = sourceWidth / sourceHeight;
                double targetAspect = (double) width / height;
                int cropWidth = sourceAspect > targetAspect
                        ? (int) Math.round(sourceHeight * targetAspect) : poster.getWidth();
                int cropHeight = sourceAspect > targetAspect
                        ? poster.getHeight() : (int) Math.round(sourceWidth / targetAspect);
                int sourceX = (poster.getWidth() - cropWidth) / 2;
                int sourceY = (poster.getHeight() - cropHeight) / 2;
                canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                canvas.drawImage(poster, x, y, x + width, y + height,
                        sourceX, sourceY, sourceX + cropWidth, sourceY + cropHeight, null);
            } else {
                paintPlaceholder(canvas, x, y, width, height, shape);
            }
            canvas.setClip(previousClip);
            canvas.setColor(getModel().isRollover() || hasFocus() ? ACCENT : LINE);
            canvas.draw(shape);
        }

        /** Draws the existing poster icon when no verified image is ready. */
        private void paintPlaceholder(Graphics2D canvas, int x, int y, int width, int height,
                                      RoundRectangle2D.Float shape) {
            canvas.setPaint(new RadialGradientPaint(
                    new Point2D.Float(x + width * .75f, y + height * .2f),
                    width * .65f,
                    new float[] {0f, 1f},
                    new Color[] {new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 70),
                            new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 0)}));
            canvas.fill(shape);
            int centerX = x + width / 2;
            int centerY = y + height / 2 - 11;
            canvas.setColor(new Color(0x83AE99));
            canvas.setStroke(new BasicStroke(2f));
            canvas.drawRoundRect(centerX - 19, centerY - 16, 38, 31, 6, 6);
            canvas.drawLine(centerX - 10, centerY - 16, centerX - 10, centerY + 15);
            canvas.drawLine(centerX + 10, centerY - 16, centerX + 10, centerY + 15);
            canvas.setFont(getFont().deriveFont(Font.BOLD, 10f));
            String caption = "POSTER";
            int captionWidth = canvas.getFontMetrics().stringWidth(caption);
            canvas.drawString(caption, centerX - captionWidth / 2, centerY + 40);
        }
    }

    /** Paints filled buttons and cards with the gallery's rounded green style. */
    private static class RoundedButton extends JButton {
        private final boolean primary;
        private final Color primaryFill;

        private RoundedButton(String text, boolean primary) {
            this(text, primary, ACCENT);
        }

        /** Allows the confirmed delete action to use a distinct warning color. */
        private RoundedButton(String text, boolean primary, Color primaryFill) {
            super(text);
            this.primary = primary;
            this.primaryFill = primaryFill;
            setBorder(BorderFactory.createEmptyBorder(9, 10, 10, 10));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setForeground(primary ? Color.WHITE : TEXT);
            setFont(getFont().deriveFont(Font.BOLD, primary ? 14f : 13f));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = primary ? primaryFill : (getModel().isRollover() ? SOFT : SURFACE);
            canvas.setColor(fill);
            canvas.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 34, 34);
            if (!primary || hasFocus()) {
                canvas.setColor(hasFocus() ? TEXT : (getModel().isRollover() ? ACCENT : LINE));
                canvas.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 34, 34);
            }
            canvas.dispose();
            super.paintComponent(graphics);
        }
    }

    /** Draws a magnifying glass inside a clickable, labeled search control. */
    private static final class SearchIconButton extends JButton {
        private SearchIconButton() {
            setPreferredSize(new Dimension(64, 44));
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (getModel().isRollover() || hasFocus()) {
                canvas.setColor(SOFT);
                canvas.fillOval(19, 7, 31, 31);
            }
            canvas.setColor(MUTED);
            canvas.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            canvas.drawOval(27, 14, 13, 13);
            canvas.drawLine(39, 27, 45, 33);
            canvas.dispose();
        }
    }

    /** Gives the empty search box a visible title-search hint. */
    private static final class SearchTextField extends JTextField {
        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (getText().isEmpty() && !hasFocus()) {
                Graphics2D canvas = (Graphics2D) graphics.create();
                canvas.setColor(MUTED);
                canvas.setFont(getFont());
                int baseline = (getHeight() + canvas.getFontMetrics().getAscent()) / 2 - 2;
                canvas.drawString("Search movie titles", getInsets().left, baseline);
                canvas.dispose();
            }
        }
    }

    /** Adds a rounded surface beneath the search and rating controls. */
    private static final class RoundedPanel extends JPanel {
        private final Color fill;
        private final Color outline;
        private final int radius;
        private JComponent focusTarget;

        private RoundedPanel(Color fill, Color outline, int radius) {
            this.fill = fill;
            this.outline = outline;
            this.radius = radius;
            setOpaque(false);
        }

        /** Uses a rounded focus outline for a control inside this surface. */
        private void setFocusTarget(JComponent control) {
            focusTarget = control;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setColor(fill);
            canvas.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius * 2, radius * 2);
            canvas.dispose();
            super.paintComponent(graphics);
        }

        @Override
        protected void paintBorder(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setColor(focusTarget != null && focusTarget.hasFocus() ? ACCENT : outline);
            canvas.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius * 2, radius * 2);
            canvas.dispose();
        }
    }

    /** Gives hour, minute, and star inputs the same rounded outline. */
    private static final class RoundedTextField extends JTextField {
        private RoundedTextField(int columns) {
            super(columns);
            setOpaque(false);
            setForeground(TEXT);
            setCaretColor(TEXT);
            setSelectionColor(ACCENT);
            setSelectedTextColor(Color.WHITE);
            setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 13));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setColor(SURFACE);
            canvas.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 34, 34);
            canvas.setColor(hasFocus() ? ACCENT : LINE);
            canvas.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 34, 34);
            canvas.dispose();
            super.paintComponent(graphics);
        }
    }

    /** Draws a rounded selection control without native square button layers. */
    private static final class RoundedSelector extends JButton {
        private RoundedSelector(String initialValue) {
            super(initialValue);
            setFont(getFont().deriveFont(Font.PLAIN, 13f));
            setForeground(TEXT);
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        /** Returns the choice currently shown to the user. */
        private String getSelectedValue() {
            return getText();
        }

        /** Changes the visible and accessible choice. */
        private void setSelectedValue(String value) {
            setText(value);
            repaint();
        }

        /** Paints one rounded surface, label, and chevron. */
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.setColor(SURFACE);
            canvas.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 32, 32);
            canvas.setColor(hasFocus() ? ACCENT : LINE);
            canvas.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 32, 32);
            canvas.setFont(getFont());
            canvas.setColor(TEXT);
            FontMetrics metrics = canvas.getFontMetrics();
            int baseline = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
            canvas.drawString(getText(), 13, baseline);
            canvas.setColor(MUTED);
            canvas.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int centerX = getWidth() - 19;
            int centerY = getHeight() / 2;
            canvas.drawLine(centerX - 4, centerY - 2, centerX, centerY + 2);
            canvas.drawLine(centerX, centerY + 2, centerX + 4, centerY - 2);
            canvas.dispose();
        }
    }

    /** Draws each menu choice with a rounded highlight on hover or selection. */
    private final class AgeMenuOption extends JButton {
        private AgeMenuOption(String rating) {
            super(rating);
            setFont(getFont().deriveFont(Font.PLAIN, 13f));
            setForeground(TEXT);
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        /** Paints text directly, avoiding a square native menu selection. */
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (getModel().isRollover() || hasFocus() || getText().equals(certificateSelector.getSelectedValue())) {
                canvas.setColor(SOFT);
                canvas.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            }
            canvas.setFont(getFont());
            canvas.setColor(TEXT);
            FontMetrics metrics = canvas.getFontMetrics();
            int baseline = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
            canvas.drawString(getText(), 9, baseline);
            canvas.dispose();
        }
    }

    /** Makes the result scrollbar quiet against the preview's dark page color. */
    private static final class GalleryScrollBarUI extends BasicScrollBarUI {
        /** Paints the empty scrollbar track as part of the page background. */
        @Override
        protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
            graphics.setColor(BACKGROUND);
            graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        /** Uses a narrow rounded thumb for long movie lists. */
        @Override
        protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
            if (bounds.isEmpty()) {
                return;
            }
            graphics.setColor(LINE);
            graphics.fillRoundRect(bounds.x + 2, bounds.y, bounds.width - 4,
                    bounds.height, 8, 8);
        }

        /** Removes the native light arrow at the start of the track. */
        @Override
        protected JButton createDecreaseButton(int orientation) {
            return emptyArrow();
        }

        /** Removes the native light arrow at the end of the track. */
        @Override
        protected JButton createIncreaseButton(int orientation) {
            return emptyArrow();
        }

        /** Creates a zero-height arrow so mouse wheel and thumb scrolling remain available. */
        private JButton emptyArrow() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension(0, 0));
            button.setMinimumSize(new Dimension(0, 0));
            button.setMaximumSize(new Dimension(0, 0));
            return button;
        }
    }

    /** Styles native tabs to match the gallery's simple underline navigation. */
    private static final class GalleryTabs extends BasicTabbedPaneUI {
        /** Draws a full-width divider and a stronger mark under the selected tab. */
        @Override
        protected void paintTabArea(Graphics graphics, int placement, int selectedIndex) {
            super.paintTabArea(graphics, placement, selectedIndex);
            graphics.setColor(LINE);
            int bottom = calculateTabAreaHeight(placement, runCount, maxTabHeight) - 1;
            graphics.drawLine(0, bottom, tabPane.getWidth(), bottom);
            if (selectedIndex >= 0) {
                Rectangle selected = rects[selectedIndex];
                graphics.setColor(ACCENT);
                graphics.fillRoundRect(selected.x + 8, bottom - 2,
                        selected.width - 16, 3, 3, 3);
            }
        }

        @Override
        protected void paintContentBorder(Graphics graphics, int placement, int selectedIndex) {
            // The page uses its own spacing and background below the tab labels.
        }

        /** Keeps the tab label area flush with the page background. */
        @Override
        protected void paintTabBackground(Graphics graphics, int placement, int index,
                                          int x, int y, int width, int height, boolean selected) {
            graphics.setColor(BACKGROUND);
            graphics.fillRect(x, y, width, height);
        }

        @Override
        protected void paintTabBorder(Graphics graphics, int placement, int index,
                                      int x, int y, int width, int height, boolean selected) {
            // The selected underline supplies the only tab decoration.
        }

        @Override
        protected int calculateTabWidth(int placement, int index, java.awt.FontMetrics metrics) {
            return super.calculateTabWidth(placement, index, metrics) + 22;
        }
    }

    /** Shows a nonblocking success message and fades it after a short pause. */
    private static final class SuccessToast extends JComponent {
        private long startedAt;
        private Timer timer;

        private SuccessToast() {
            setVisible(false);
        }

        private void showSuccess() {
            if (timer != null) {
                timer.stop();
            }
            startedAt = System.currentTimeMillis();
            setVisible(true);
            timer = new Timer(40, event -> {
                if (System.currentTimeMillis() - startedAt >= 3200) {
                    timer.stop();
                    setVisible(false);
                } else {
                    repaint();
                }
            });
            timer.start();
        }

        /** Removes an earlier success message when another editor opens. */
        private void hideSuccess() {
            if (timer != null) {
                timer.stop();
            }
            setVisible(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D canvas = (Graphics2D) graphics.create();
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            long elapsed = System.currentTimeMillis() - startedAt;
            float opacity = elapsed < 2200 ? 1f : Math.max(0f, 1f - (elapsed - 2200) / 1000f);
            canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
            canvas.setColor(ACCENT);
            canvas.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 34, 34);
            canvas.setColor(Color.WHITE);
            canvas.setFont(getFont().deriveFont(Font.BOLD, 14f));
            String text = "Success";
            int x = (getWidth() - canvas.getFontMetrics().stringWidth(text)) / 2;
            int y = (getHeight() + canvas.getFontMetrics().getAscent()) / 2 - 3;
            canvas.drawString(text, x, y);
            canvas.dispose();
        }
    }
}
