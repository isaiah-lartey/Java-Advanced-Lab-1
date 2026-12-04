import com.amalitech.training.dua.cli.CommandLine;
import com.amalitech.training.dua.exception.NoManifestsFoundException;
import com.amalitech.training.dua.exception.TallyIncompleteException;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

// Thin launcher so "java -cp target/classes BatchTally run" keeps working.
// All the work lives in the com.amalitech.training.dua packages.
public class BatchTally {

    public static void main(String[] args) {
        try {
            CommandLine.execute(args);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            exitWithError(e);
        } catch (IOException | TimeoutException | TallyIncompleteException
                | NoManifestsFoundException | IllegalArgumentException e) {
            exitWithError(e);
        }
    }

    private static void exitWithError(Exception exception) {
        System.err.println("Error: " + exception.getMessage());
        if (exception instanceof TallyIncompleteException incomplete) {
            incomplete.failures().forEach(failure ->
                    System.err.println("  " + failure.getMessage()));
        }
        System.exit(1);
    }
}