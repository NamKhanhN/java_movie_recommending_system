package movierec;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import movierec.Ratings.Rating;
import movierec.Recommender.Recommendation;

/** The window: browse and rate movies on the left, see recommendations on the right. */
public final class App extends JPanel {

    private static final int RECOMMENDATION_COUNT = 10;
    private static final String ANY_GENRE = "All genres";

    private static final Color BACKGROUND = new Color(0xF5F6F8);
    private static final Color BORDER = new Color(0xDDE0E6);
    private static final Color TEXT = new Color(0x1D2129);
    private static final Color MUTED = new Color(0x5B6472);
    private static final Color SELECTED = new Color(0xDCE8FB);
    private static final Color LIKED = new Color(0x1B7A43);
    private static final Color DISLIKED = new Color(0xB3362B);

    private final Catalog catalog;
    private final Recommender recommender;
    private final Ratings ratings;

    private final JTextField search = new JTextField();
    private final JComboBox<String> genre = new JComboBox<>();
    private final DefaultListModel<Movie> listModel = new DefaultListModel<>();
    private final JList<Movie> list = new JList<>(listModel);
    private final JLabel status = new JLabel();
    private final JButton like = new JButton("Like");
    private final JButton dislike = new JButton("Dislike");
    private final JButton clear = new JButton("Clear rating");
    private final JButton reset = new JButton("Reset all");
    private final JPanel cards = new CardList();
    private final JScrollPane cardScroll = new JScrollPane(cards,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

    public App(Catalog catalog, Ratings ratings) {
        super(new BorderLayout());
        this.catalog = catalog;
        this.ratings = ratings;
        this.recommender = new Recommender(catalog.movies());

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, browsePanel(), recommendationPanel());
        split.setResizeWeight(0.45);
        split.setDividerLocation(440);
        split.setBorder(null);
        add(split);

        updateList();
        updateRecommendations();
    }

    private JComponent browsePanel() {
        genre.addItem(ANY_GENRE);
        catalog.genres().forEach(genre::addItem);
        genre.addActionListener(e -> updateList());
        genre.getAccessibleContext().setAccessibleName("Genre");
        search.getAccessibleContext().setAccessibleName("Search movies");
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateList(); }
            @Override public void removeUpdate(DocumentEvent e) { updateList(); }
            @Override public void changedUpdate(DocumentEvent e) { updateList(); }
        });

        JLabel searchLabel = new JLabel("Search");
        searchLabel.setLabelFor(search);
        JPanel filters = new JPanel(new BorderLayout(8, 0));
        filters.setOpaque(false);
        filters.add(searchLabel, BorderLayout.WEST);
        filters.add(search);
        filters.add(genre, BorderLayout.EAST);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(heading("Rate movies you've seen"), BorderLayout.NORTH);
        top.add(filters);

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new MovieRenderer());
        list.addListSelectionListener(e -> updateButtons());
        list.getAccessibleContext().setAccessibleName("Movies");
        bindKey("L", Rating.LIKED);
        bindKey("D", Rating.DISLIKED);
        bindKey("DELETE", null);

        like.addActionListener(e -> rateSelected(Rating.LIKED));
        dislike.addActionListener(e -> rateSelected(Rating.DISLIKED));
        clear.addActionListener(e -> rateSelected(null));
        reset.addActionListener(e -> resetAll());
        like.setToolTipText("Shortcut: L");
        dislike.setToolTipText("Shortcut: D");
        clear.setToolTipText("Shortcut: Delete");

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.setOpaque(false);
        List.of(like, dislike, clear, reset).forEach(buttons::add);
        status.setForeground(MUTED);
        status.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        bottom.add(status, BorderLayout.NORTH);
        bottom.add(buttons);

        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        return column(top, scroll, bottom);
    }

    private JComponent recommendationPanel() {
        cardScroll.setBorder(null);
        cardScroll.getViewport().setBackground(BACKGROUND);
        cardScroll.getVerticalScrollBar().setUnitIncrement(16);
        return column(heading("Recommended for you"), cardScroll, null);
    }

    private static JPanel column(JComponent top, JComponent middle, JComponent bottom) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(BACKGROUND);
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        panel.add(top, BorderLayout.NORTH);
        panel.add(middle);
        if (bottom != null) {
            panel.add(bottom, BorderLayout.SOUTH);
        }
        return panel;
    }

    private void bindKey(String key, Rating rating) {
        list.getInputMap().put(KeyStroke.getKeyStroke(key), key);
        list.getActionMap().put(key, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { rateSelected(rating); }
        });
    }

    private void updateList() {
        Movie selected = list.getSelectedValue();
        String chosen = (String) genre.getSelectedItem();
        List<Movie> matches = catalog.search(search.getText(), ANY_GENRE.equals(chosen) ? null : chosen);
        listModel.clear();
        listModel.addAll(matches);
        if (selected != null) {
            list.setSelectedValue(selected, true);
        }
        updateButtons();
    }

    private void updateButtons() {
        Movie selected = list.getSelectedValue();
        Rating rating = selected == null ? null : ratings.get(selected);
        like.setEnabled(selected != null && rating != Rating.LIKED);
        dislike.setEnabled(selected != null && rating != Rating.DISLIKED);
        clear.setEnabled(rating != null);
        int likes = ratings.liked().size();
        int dislikes = ratings.disliked().size();
        reset.setEnabled(likes + dislikes > 0);
        status.setText(listModel.isEmpty() ? "No movies match your search."
                : listModel.size() + " movies shown, " + likes + " liked, " + dislikes + " disliked");
    }

    private void rateSelected(Rating rating) {
        Movie selected = list.getSelectedValue();
        if (selected != null) {
            rate(selected, rating);
        }
    }

    private void rate(Movie movie, Rating rating) {
        try {
            ratings.set(movie, rating);
        } catch (IOException e) {
            showSaveError(e);
        }
        ratingsChanged();
    }

    private void resetAll() {
        int answer = JOptionPane.showConfirmDialog(this, "Remove all your ratings?", "Reset all",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            ratings.clear();
        } catch (IOException e) {
            showSaveError(e);
        }
        ratingsChanged();
    }

    private void showSaveError(IOException e) {
        JOptionPane.showMessageDialog(this, "Your ratings couldn't be saved, so they'll be lost when you close the app.\n" + e,
                "Couldn't save", JOptionPane.ERROR_MESSAGE);
    }

    private void ratingsChanged() {
        list.repaint();
        updateButtons();
        updateRecommendations();
    }

    private void updateRecommendations() {
        cards.removeAll();
        List<Recommendation> results = recommender.recommend(ratings.liked(), ratings.disliked(), RECOMMENDATION_COUNT);
        if (results.isEmpty()) {
            cards.add(label(ratings.liked().isEmpty()
                    ? "Like a movie or two on the left to get recommendations."
                    : "Nothing left to recommend. Try liking a few different movies.", MUTED, Font.PLAIN, 14));
        }
        for (Recommendation r : results) {
            cards.add(card(r));
            cards.add(Box.createVerticalStrut(10));
        }
        cards.revalidate();
        cards.repaint();
        SwingUtilities.invokeLater(() -> cardScroll.getVerticalScrollBar().setValue(0));
    }

    private JComponent card(Recommendation r) {
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(label(r.movie().id(), TEXT, Font.BOLD, 15));
        text.add(Box.createVerticalStrut(3));
        text.add(label(details(r.movie()), MUTED, Font.PLAIN, 12));
        text.add(Box.createVerticalStrut(6));
        text.add(label("Because you liked " + r.because().title(), TEXT, Font.PLAIN, 12));
        text.add(label("In common: " + String.join(", ", r.shared()), MUTED, Font.PLAIN, 12));

        // Fill the card's width, so text is never clipped by a slightly too narrow label.
        for (Component line : text.getComponents()) {
            line.setMaximumSize(new Dimension(Integer.MAX_VALUE, line.getPreferredSize().height));
        }

        JButton likeButton = new JButton("Like");
        JButton dislikeButton = new JButton("Dislike");
        likeButton.addActionListener(e -> rate(r.movie(), Rating.LIKED));
        dislikeButton.addActionListener(e -> rate(r.movie(), Rating.DISLIKED));
        likeButton.getAccessibleContext().setAccessibleName("Like " + r.movie().title());
        dislikeButton.getAccessibleContext().setAccessibleName("Dislike " + r.movie().title());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.setOpaque(false);
        buttons.add(likeButton);
        buttons.add(dislikeButton);

        JPanel card = new JPanel(new BorderLayout(12, 0));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(12, 14, 12, 10)));
        card.add(text);
        card.add(buttons, BorderLayout.EAST);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
        return card;
    }

    private static String details(Movie movie) {
        return String.join(", ", movie.directors()) + "  |  " + String.join(", ", movie.genres());
    }

    private static JLabel heading(String text) {
        return label(text, TEXT, Font.BOLD, 18);
    }

    private static JLabel label(String text, Color color, int style, int size) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(label.getFont().deriveFont(style, size));
        return label;
    }

    /** Stacks cards vertically and keeps them as wide as the scroll area. */
    private static final class CardList extends JPanel implements Scrollable {
        CardList() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(BACKGROUND);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return r.height; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private final class MovieRenderer extends JPanel implements ListCellRenderer<Movie> {
        private final JLabel title = label("", TEXT, Font.BOLD, 13);
        private final JLabel details = label("", MUTED, Font.PLAIN, 12);
        private final JLabel badge = label("", TEXT, Font.BOLD, 12);

        MovieRenderer() {
            super(new BorderLayout(8, 2));
            JPanel text = new JPanel(new BorderLayout(0, 2));
            text.setOpaque(false);
            text.add(title, BorderLayout.NORTH);
            text.add(details);
            badge.setHorizontalAlignment(SwingConstants.RIGHT);
            add(text);
            add(badge, BorderLayout.EAST);
            setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Movie> list, Movie movie, int index,
                boolean selected, boolean focused) {
            Rating rating = ratings.get(movie);
            title.setText(movie.id());
            details.setText(details(movie));
            badge.setText(rating == null ? "" : rating == Rating.LIKED ? "Liked" : "Disliked");
            badge.setForeground(rating == Rating.LIKED ? LIKED : DISLIKED);
            setBackground(selected ? SELECTED : Color.WHITE);
            getAccessibleContext().setAccessibleName(movie.id() + " " + badge.getText());
            return this;
        }

        /** Lets long titles be cut off with "..." instead of making the list scroll sideways. */
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(100, super.getPreferredSize().height);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
                // The default look and feel works too.
            }
            try {
                Path file = Path.of(System.getProperty("user.home"), ".movie-recommender", "ratings.txt");
                JFrame frame = new JFrame("Movie Recommender");
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.setContentPane(new App(Catalog.loadBundled(), new Ratings(file)));
                frame.setSize(1040, 700);
                frame.setMinimumSize(new Dimension(880, 480));
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Movie Recommender couldn't start",
                        JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }
}
