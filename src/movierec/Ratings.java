package movierec;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What the user liked and disliked, saved to a small text file after every change. */
public final class Ratings {

    public enum Rating { LIKED, DISLIKED }

    private final Path file;
    private final Set<String> liked = new LinkedHashSet<>();
    private final Set<String> disliked = new LinkedHashSet<>();

    public Ratings(Path file) throws IOException {
        this.file = file;
        if (Files.exists(file)) {
            for (String line : Files.readAllLines(file)) {
                if (line.startsWith("+")) {
                    liked.add(line.substring(1));
                } else if (line.startsWith("-")) {
                    disliked.add(line.substring(1));
                }
            }
        }
    }

    public Set<String> liked() {
        return Set.copyOf(liked);
    }

    public Set<String> disliked() {
        return Set.copyOf(disliked);
    }

    /** The rating for a movie, or null if it has none. */
    public Rating get(Movie movie) {
        if (liked.contains(movie.id())) {
            return Rating.LIKED;
        }
        return disliked.contains(movie.id()) ? Rating.DISLIKED : null;
    }

    /** Sets a movie's rating, replacing any earlier one. Null clears it. */
    public void set(Movie movie, Rating rating) throws IOException {
        liked.remove(movie.id());
        disliked.remove(movie.id());
        if (rating == Rating.LIKED) {
            liked.add(movie.id());
        } else if (rating == Rating.DISLIKED) {
            disliked.add(movie.id());
        }
        save();
    }

    public void clear() throws IOException {
        liked.clear();
        disliked.clear();
        save();
    }

    private void save() throws IOException {
        List<String> lines = new ArrayList<>();
        liked.forEach(id -> lines.add("+" + id));
        disliked.forEach(id -> lines.add("-" + id));
        Path target = file.toAbsolutePath();
        Files.createDirectories(target.getParent());
        // Write to a second file first, so a crash midway can't destroy the saved ratings.
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.write(temp, lines);
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }
}
