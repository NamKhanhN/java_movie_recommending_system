package movierec;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** The list of movies, plus search over it. */
public final class Catalog {

    private final List<Movie> movies;

    public Catalog(List<Movie> movies) {
        this.movies = List.copyOf(movies);
    }

    public static Catalog loadBundled() throws IOException {
        try (InputStream in = Catalog.class.getResourceAsStream("/movies.txt")) {
            if (in == null) {
                throw new IOException("movies.txt not found. Is the resources folder on the classpath?");
            }
            return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    static Catalog parse(Reader source) throws IOException {
        List<Movie> movies = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        BufferedReader reader = new BufferedReader(source);
        String line;
        for (int number = 1; (line = reader.readLine()) != null; number++) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            Movie movie = parseLine(line, number);
            if (!ids.add(movie.id())) {
                throw new IOException("Line " + number + ": duplicate movie " + movie.id());
            }
            movies.add(movie);
        }
        return new Catalog(movies);
    }

    private static Movie parseLine(String line, int number) throws IOException {
        String[] fields = line.split("\\|", -1);
        if (fields.length != 5) {
            throw new IOException("Line " + number + ": expected 5 fields but found " + fields.length);
        }
        int year;
        try {
            year = Integer.parseInt(fields[1].trim());
        } catch (NumberFormatException e) {
            throw new IOException("Line " + number + ": invalid year '" + fields[1] + "'", e);
        }
        return new Movie(fields[0].trim(), year, list(fields[2]), list(fields[3]), list(fields[4]));
    }

    private static List<String> list(String field) {
        return Arrays.stream(field.split(";")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public List<Movie> movies() {
        return movies;
    }

    public Set<String> genres() {
        Set<String> genres = new TreeSet<>();
        movies.forEach(m -> genres.addAll(m.genres()));
        return genres;
    }

    /**
     * Movies matching every word of the query in their title, year, directors, genres or keywords.
     * Case and accents are ignored. A null genre means any genre.
     */
    public List<Movie> search(String query, String genre) {
        String[] words = normalize(query).trim().split("\\s+");
        return movies.stream()
                .filter(m -> genre == null || m.genres().contains(genre))
                .filter(m -> {
                    String text = searchText(m);
                    return Arrays.stream(words).allMatch(text::contains);
                })
                .toList();
    }

    private static String searchText(Movie m) {
        return normalize(String.join(" ", m.title(), String.valueOf(m.year()), String.join(" ", m.directors()),
                String.join(" ", m.genres()), String.join(" ", m.keywords())));
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
