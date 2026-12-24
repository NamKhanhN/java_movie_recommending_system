package movierec;

import java.util.List;

public record Movie(String title, int year, List<String> directors, List<String> genres, List<String> keywords) {

    /** Unique within the catalog, and used as the key in the saved ratings file. */
    public String id() {
        return title + " (" + year + ")";
    }
}
