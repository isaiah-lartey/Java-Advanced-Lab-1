import com.amalitech.training.dua.cli.CommandLine;

// Thin launcher so "java -cp target/classes BatchTally run" keeps working.
// All the work lives in the com.amalitech.training.dua packages.
public class BatchTally {

    public static void main(String[] args) throws Exception {
        CommandLine.execute(args);
    }
}