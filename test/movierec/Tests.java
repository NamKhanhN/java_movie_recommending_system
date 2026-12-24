package movierec;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import movierec.Ratings.Rating;
import movierec.Recommender.Recommendation;

/** Plain Java tests, so the project needs no test library. Exits with status 1 on failure. */
public final class Tests {

    private interface Test {
        void run() throws Exception;
    }

    private static int failures;

    public static void main(String[] args) throws Exception {
        Catalog catalog = Catalog.loadBundled();
        Recommender recommender = new Recommender(catalog.movies());

        test("bundled movies all have directors, genres and keywords", () -> {
            check(catalog.movies().size() > 100, "catalog is too small");
            for (Movie m : catalog.movies()) {
                check(!m.directors().isEmpty() && !m.genres().isEmpty() && !m.keywords().isEmpty(), m.id());
            }
        });

        test("malformed and duplicate lines are rejected with a line number", () -> {
            for (String bad : List.of("A|2000|X|Drama", "A|soon|X|Drama|k", "A|2000|X|Drama|k\nA|2000|Y|Crime|k")) {
                try {
                    Catalog.parse(new StringReader(bad));
                } catch (IOException e) {
                    check(e.getMessage().startsWith("Line "), e.getMessage());
                    continue;
                }
                throw new AssertionError("accepted: " + bad);
            }
        });

        test("search ignores case and accents and matches every word", () -> {
            check(ids(catalog.search("amelie", null)).equals(List.of("Amélie (2001)")), "accents");
            check(ids(catalog.search("NOLAN heist", null)).equals(List.of("Inception (2010)")), "all words");
            check(catalog.search("", null).size() == catalog.movies().size(), "empty query");
            check(catalog.search("", "Western").stream().allMatch(m -> m.genres().contains("Western")), "genre");
            check(catalog.search("zzzz", null).isEmpty(), "no match");
        });

        test("nothing is recommended without a like", () -> {
            check(recommender.recommend(Set.of(), Set.of(), 10).isEmpty(), "no ratings");
            check(recommender.recommend(Set.of(), Set.of("Alien (1979)"), 10).isEmpty(), "only a dislike");
            check(recommender.recommend(Set.of("Not A Movie (1900)"), Set.of(), 10).isEmpty(), "unknown movie");
        });

        test("similar movies are recommended", () -> {
            check(recommended(recommender, Set.of("Alien (1979)"), Set.of()).contains("Aliens (1986)"), "Alien");
            check(recommended(recommender, Set.of("Spirited Away (2001)"), Set.of())
                    .contains("My Neighbor Totoro (1988)"), "Spirited Away");
        });

        test("movies with no genre in common are not recommended", () -> {
            check(rank(recommender, Set.of("Titanic (1997)"), Set.of(), "Airplane! (1980)") == -1, "Titanic");
            check(rank(recommender, Set.of("Airplane! (1980)"), Set.of(), "Titanic (1997)") == -1, "Airplane!");
        });

        test("rated movies are never recommended", () -> {
            Set<String> liked = Set.of("Alien (1979)");
            Set<String> disliked = Set.of("Aliens (1986)");
            for (Recommendation r : recommender.recommend(liked, disliked, 1000)) {
                check(!liked.contains(r.movie().id()) && !disliked.contains(r.movie().id()), r.movie().id());
            }
        });

        test("a dislike pushes similar movies down", () -> {
            Set<String> liked = Set.of("Toy Story (1995)", "Halloween (1978)");
            int before = rank(recommender, liked, Set.of(), "Scream (1996)");
            int after = rank(recommender, liked, Set.of("The Exorcist (1973)", "Psycho (1960)"), "Scream (1996)");
            check(before >= 0 && (after == -1 || after > before), before + " -> " + after);
        });

        test("every recommendation has a reason and the limit is respected", () -> {
            for (Movie m : catalog.movies()) {
                List<Recommendation> results = recommender.recommend(Set.of(m.id()), Set.of(), 5);
                check(results.size() == 5, m.id() + " gave " + results.size());
                for (Recommendation r : results) {
                    check(r.because().equals(m) && !r.shared().isEmpty(), m.id() + " -> " + r);
                }
            }
        });

        test("ratings survive a restart and can be changed and cleared", () -> {
            Path dir = Files.createTempDirectory("movierec");
            Path file = dir.resolve("nested").resolve("ratings.txt");
            try {
                Movie amelie = catalog.search("amelie", null).getFirst();
                Movie alien = catalog.search("aliens cameron", null).getFirst();
                Ratings ratings = new Ratings(file);
                ratings.set(amelie, Rating.LIKED);
                ratings.set(alien, Rating.LIKED);
                ratings.set(alien, Rating.DISLIKED);
                Ratings reloaded = new Ratings(file);
                check(reloaded.get(amelie) == Rating.LIKED, "accented title");
                check(reloaded.get(alien) == Rating.DISLIKED && reloaded.liked().size() == 1, "changed rating");
                reloaded.set(amelie, null);
                check(new Ratings(file).get(amelie) == null, "cleared rating");
                reloaded.clear();
                check(new Ratings(file).disliked().isEmpty(), "clear all");
            } finally {
                Files.deleteIfExists(file);
                Files.deleteIfExists(file.getParent());
                Files.deleteIfExists(dir);
            }
        });

        System.out.println(failures == 0 ? "All tests passed." : failures + " failed.");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static List<String> ids(List<Movie> movies) {
        return movies.stream().map(Movie::id).toList();
    }

    private static List<String> recommended(Recommender recommender, Set<String> liked, Set<String> disliked) {
        return recommender.recommend(liked, disliked, 5).stream().map(r -> r.movie().id()).toList();
    }

    private static int rank(Recommender recommender, Set<String> liked, Set<String> disliked, String id) {
        return recommender.recommend(liked, disliked, 1000).stream().map(r -> r.movie().id()).toList().indexOf(id);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void test(String name, Test test) {
        try {
            test.run();
            System.out.println("PASS  " + name);
        } catch (Exception | AssertionError e) {
            failures++;
            System.out.println("FAIL  " + name + ": " + e);
        }
    }
}
