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
        printCauseChain(exception.getCause());
        if (exception instanceof TallyIncompleteException incomplete) {
            incomplete.failures().forEach(failure ->
                    printFailure(failure));
        }
        System.exit(1);
    }

    private static void printFailure(Throwable failure) {
        System.err.println("  worker failure: " + failure);
        printCauseChain(failure.getCause());
    }

    private static void printCauseChain(Throwable cause) {
        for (Throwable current = cause; current != null; current = current.getCause()) {
            System.err.println("  caused by: " + current);
        }
    }
}