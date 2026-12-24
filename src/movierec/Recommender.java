package movierec;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Content-based recommender. Each movie becomes a vector of its directors, genres and keywords,
 * where rarer features count for more. Liked movies pull the taste profile towards them,
 * disliked movies push it away, and unrated movies are ranked by how well they match.
 */
public final class Recommender {

    private static final double DISLIKE_WEIGHT = 0.5;
    /** Genres are common, so rarity alone would undervalue them. */
    private static final double GENRE_WEIGHT = 1.5;
    /** How strongly to avoid filling the list with near-identical movies. */
    private static final double VARIETY = 0.25;
    private static final int MAX_REASONS = 3;

    /** A suggested movie, the liked movie it most resembles, and what the two share. */
    public record Recommendation(Movie movie, Movie because, List<String> shared) {
    }

    private record Scored(Movie movie, double score) {
    }

    private final Map<String, Movie> byId = new LinkedHashMap<>();
    private final Map<String, Map<String, Double>> vectors = new HashMap<>();

    public Recommender(Collection<Movie> movies) {
        Map<String, Integer> counts = new HashMap<>();
        for (Movie movie : movies) {
            byId.put(movie.id(), movie);
            features(movie).forEach(f -> counts.merge(f, 1, Integer::sum));
        }
        for (Movie movie : movies) {
            Map<String, Double> vector = new HashMap<>();
            for (String feature : features(movie)) {
                int count = counts.get(feature);
                if (count > 1) { // a feature only one movie has can never match anything
                    double weight = feature.startsWith("genre:") ? GENRE_WEIGHT : 1;
                    vector.put(feature, weight * Math.log(1 + (double) movies.size() / count));
                }
            }
            vectors.put(movie.id(), normalized(vector));
        }
    }

    /** Returns an empty list until at least one known movie is liked. */
    public List<Recommendation> recommend(Set<String> likedIds, Set<String> dislikedIds, int limit) {
        List<Movie> liked = byId.values().stream().filter(m -> likedIds.contains(m.id())).toList();
        Set<String> likedGenres = liked.stream().flatMap(m -> m.genres().stream()).collect(Collectors.toSet());
        Map<String, Double> profile = new HashMap<>();
        liked.forEach(m -> addTo(profile, vector(m), 1));
        dislikedIds.stream().filter(byId::containsKey).forEach(id -> addTo(profile, vectors.get(id), -DISLIKE_WEIGHT));
        Map<String, Double> taste = normalized(profile);

        List<Scored> candidates = new ArrayList<>();
        for (Movie movie : byId.values()) {
            if (likedIds.contains(movie.id()) || dislikedIds.contains(movie.id())) {
                continue;
            }
            // Otherwise one shared keyword could lead from Titanic to Airplane!
            if (movie.genres().stream().noneMatch(likedGenres::contains)) {
                continue;
            }
            double score = dot(taste, vector(movie));
            if (score > 0) {
                candidates.add(new Scored(movie, score));
            }
        }

        List<Recommendation> results = new ArrayList<>();
        List<Movie> picked = new ArrayList<>();
        while (results.size() < limit && !candidates.isEmpty()) {
            Scored best = candidates.stream()
                    .max(Comparator.comparingDouble(c -> c.score() - VARIETY * c.score() * closest(c.movie(), picked)))
                    .orElseThrow();
            candidates.remove(best);
            picked.add(best.movie());
            results.add(explain(best.movie(), liked));
        }
        return results;
    }

    private double closest(Movie movie, List<Movie> others) {
        return others.stream().mapToDouble(o -> dot(vector(movie), vector(o))).max().orElse(0);
    }

    private Recommendation explain(Movie movie, List<Movie> liked) {
        Map<String, Double> vector = vector(movie);
        Movie because = liked.stream()
                .max(Comparator.comparingDouble(l -> dot(vector, vector(l))))
                .orElseThrow();
        List<String> shared = vector.entrySet().stream()
                .filter(e -> vector(because).containsKey(e.getKey()))
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(MAX_REASONS)
                .map(e -> e.getKey().substring(e.getKey().indexOf(':') + 1))
                .toList();
        return new Recommendation(movie, because, shared);
    }

    private Map<String, Double> vector(Movie movie) {
        return vectors.get(movie.id());
    }

    /** The prefix keeps, say, the Music genre apart from the music keyword. */
    private static List<String> features(Movie movie) {
        List<String> features = new ArrayList<>();
        movie.directors().forEach(d -> features.add("director:" + d));
        movie.genres().forEach(g -> features.add("genre:" + g));
        movie.keywords().forEach(k -> features.add("keyword:" + k));
        return features;
    }

    private static void addTo(Map<String, Double> target, Map<String, Double> vector, double weight) {
        vector.forEach((feature, value) -> target.merge(feature, weight * value, Double::sum));
    }

    private static double dot(Map<String, Double> a, Map<String, Double> b) {
        double sum = 0;
        for (Map.Entry<String, Double> e : a.entrySet()) {
            sum += e.getValue() * b.getOrDefault(e.getKey(), 0.0);
        }
        return sum;
    }

    private static Map<String, Double> normalized(Map<String, Double> vector) {
        double length = Math.sqrt(dot(vector, vector));
        if (length == 0) {
            return Map.of();
        }
        Map<String, Double> result = new HashMap<>();
        vector.forEach((feature, value) -> result.put(feature, value / length));
        return result;
    }
}
