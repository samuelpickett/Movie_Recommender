// AI-generated code
package movies;

import java.nio.file.Files;
import java.nio.file.Path;

/** Checks that local poster credentials load without exposing the token. */
public final class PosterSetupTest {
    private PosterSetupTest() {
    }

    /** Verifies .env parsing and environment-variable precedence with fake tokens. */
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("poster-setup-");
        Path envFile = directory.resolve(".env");
        try {
            Files.writeString(envFile, "# Poster setup\nTMDB_READ_ACCESS_TOKEN='file-token'\n");
            check(GuiMain.readPosterToken(envFile, null).equals("file-token"),
                    "quoted .env token is used");
            check(GuiMain.readPosterToken(envFile, "environment-token").equals("environment-token"),
                    "process environment takes precedence");
            Files.writeString(envFile, "\uFEFFexport TMDB_READ_ACCESS_TOKEN=second-token\n");
            check(GuiMain.readPosterToken(envFile, "").equals("second-token"),
                    "UTF-8 BOM and export prefix are accepted");
            check(GuiMain.readPosterToken(directory.resolve("missing"), null).isEmpty(),
                    "missing .env keeps posters optional");
            System.out.println("All poster setup checks passed.");
        } finally {
            Files.deleteIfExists(envFile);
            Files.deleteIfExists(directory);
        }
    }

    /** Reports which setup behavior failed without including token contents. */
    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
