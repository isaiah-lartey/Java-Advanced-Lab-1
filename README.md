# Dua Timber Exporters: Daily Manifest Tally

Starter repository for the **Java Advanced** applied lab. Read the lab brief
alongside this repository; it explains the business, what you must deliver, and how
your work is assessed.

## What this is

This is the tally that reads the port's manifests, one per vessel, totals the weight loaded on each vessel and flags every container over its legal limit. It passes casual use, but under load it is unreliable: the totals are
sometimes wrong, now and then it crashes, and it leaks resources the longer it runs.
Your job is to work out why, fix it properly, and prove it is fixed without changing
the totals, flag content, or report format.

**Start here:** [Diagnosis](DIAGNOSIS.md) · [Project architecture](#project-architecture)
· [Class map](#class-and-component-map) · [Verification results](#verification-results)
· [Design decisions](#design-decisions) · [Tests](#tests) · [Improvement](#improvement-beyond-the-brief)

## Running it

Requires JDK 21 or newer (the code is compiled with `--release 21`). Sample data is already
in `data/`.

```powershell
# Compile the application and run its JUnit tests
mvn -q package

# Run the tally once
java -cp target/dua-timber-exporters.jar BatchTally run

# Compare repeated concurrent runs with the generated answer
java -cp target/dua-timber-exporters.jar BatchTally stress
java -cp target/dua-timber-exporters.jar BatchTally stress 500 8
```

`stress` reports mismatches, elapsed time, and reader counts. A mismatch causes a
nonzero process exit. Run it before and after the fixes to capture evidence.
`data/` is resolved relative to the folder where you run the command. For slower disks,
override the worker timeout with `-Ddua.timeout.minutes=5`.

To generate sample data in a separate directory, pass that directory explicitly:

```powershell
java -cp target/dua-timber-exporters.jar BatchTally generate C:\temp\dua-sample
```

Generation replaces only its own `VESSEL_*_manifest.log` files in the chosen target
directory, leaving unrelated files untouched. With no directory argument, it uses `data/`.

## Project architecture

This is a small Java command-line application targeting Java 21. It reads local manifest files, parses
each line into a domain record, processes manifests concurrently, and prints a tally.
There is no database, web server, message broker, or external service.

The run path is below. Every manifest is handled by its own task, and each task returns a private
`ManifestTally`. Nothing is shared between workers; `TallyService` merges the finished results on one thread.

```mermaid
flowchart TD
    cli["CommandLine, run command"] --> service["TallyService"]
    service -->|"submits one task per manifest"| processor["ManifestProcessor<br/>on a pool thread"]
    processor -->|"readLines closes the reader"| repo["ManifestRepository"]
    repo --> files[("manifest files")]
    processor -->|"each line"| parser["ManifestLineParser"]
    processor -->|"returns a private result"| part["ManifestTally"]
    part -->|"Future.get"| service
    service -->|"merges in sorted file order"| result["TallyResult"]
    result --> report["TallyReport prints"]
```

The development tools (data generation and the stress check) sit beside the run path:

```mermaid
flowchart LR
    cli["CommandLine"] -->|stress| stress["StressRunner"]
    cli -->|generate| gen["DataGenerator"]
    gen -->|writes| files[("manifest files")]
    gen -->|"writes answer key"| expected[("EXPECTED.txt")]
    stress -->|reads| expected
    stress -->|"tallies N times and compares exactly"| service["TallyService"]
    service -->|uses| iface["ManifestRepository"]
    file["FileManifestRepository"] -->|implements| iface
    counting["CountingFileManifestRepository"] -->|extends| file
    stress -->|"counts opens and closes"| counting
```

### Technology stack

| Layer | Technology | Version | Purpose |
| --- | --- | --- | --- |
| Required runtime | Java | 21 or newer; compiled with `--release 21` | CLI application and concurrent processing |
| Local runtime used for measurements | OpenJDK Temurin | 25.0.5.1 | Evidence in [environment.txt](evidence/environment.txt) was produced on this JDK |
| Build | Maven | 3.10.1 | Compile, package, and run tests |
| Tests | JUnit Jupiter | 5.13.4 | Unit and focused integration-style tests |
| Persistence | Local text files | N/A | Vessel manifests and `EXPECTED.txt` answer data |

### Data and run flow

The [CommandLine](src/main/java/com/amalitech/training/dua/cli/CommandLine.java) selects
`run`, `generate`, or `stress`. For `run`, [TallyService](src/main/java/com/amalitech/training/dua/service/TallyService.java)
lists files through the [ManifestRepository](src/main/java/com/amalitech/training/dua/repository/ManifestRepository.java)
interface and processes them concurrently. [FileManifestRepository](src/main/java/com/amalitech/training/dua/repository/FileManifestRepository.java)
owns local file access and closes each reader. Each line is validated by
[ManifestLineParser](src/main/java/com/amalitech/training/dua/parser/ManifestLineParser.java),
then [ManifestProcessor](src/main/java/com/amalitech/training/dua/service/ManifestProcessor.java)
applies the rules and returns an isolated per-manifest result. [TallyService](src/main/java/com/amalitech/training/dua/service/TallyService.java)
merges completed results in sorted manifest order. [TallyReport](src/main/java/com/amalitech/training/dua/report/TallyReport.java)
prints only after every worker succeeds.

### Class and component map

The domain model is a closed, sealed set of consignment types. Each type owns its weight rule;
adding a permitted type (for example transhipment) stops the build until that type implements
the rule:

```mermaid
classDiagram
    direction LR
    class ConsignmentType {
        <<sealed interface>>
        code()
        limitKg()
        limitLabel()
        isOverweight(weightKg)
    }
    class DomesticConsignment {
        <<record>>
    }
    class ExportConsignment {
        <<record>>
    }
    class ConsignmentTypes {
        fromCode(code)
    }
    class ManifestRecord {
        <<record>>
        vessel
        containerId
        weightKg
    }
    class OverweightFlag {
        <<record>>
        message()
    }
    class ManifestTally {
        <<record>>
        weightByVessel
        overweightContainers
    }
    class TallyResult {
        merge(tally)
    }
    ConsignmentType <|.. DomesticConsignment
    ConsignmentType <|.. ExportConsignment
    ConsignmentTypes ..> ConsignmentType : maps code to
    ManifestRecord --> ConsignmentType
    OverweightFlag --> ConsignmentType
    ManifestTally o-- OverweightFlag
    TallyResult ..> ManifestTally : merges
    note for ConsignmentType "Each new permitted type must implement isOverweight"
```

Every failure ends the run loudly. No partial report is printed:

```mermaid
flowchart LR
    io["IOException while reading"] -->|wrapped| read["ManifestReadException"]
    bad["Bad line, unknown type, weight 0 or less"] --> malformed["MalformedManifestException"]
    read --> future["Future.get in TallyService"]
    malformed --> future
    future -->|"every failure collected"| incomplete["TallyIncompleteException"]
    slow["Workers not done in time"] --> timeout["TimeoutException"]
    empty["No manifest files"] --> none["NoManifestsFoundException"]
    incomplete --> main["BatchTally"]
    timeout --> main
    none --> main
    main -->|"message on stderr, exit 1"| clerk(["No report is printed"])
```

### Class inventory

| Class or type | Responsibility |
| --- | --- |
| [BatchTally](src/main/java/BatchTally.java), [CommandLine](src/main/java/com/amalitech/training/dua/cli/CommandLine.java), [Command](src/main/java/com/amalitech/training/dua/cli/Command.java) | Launch the CLI and select the `run`, `generate`, or `stress` command. |
| [TallyConfig](src/main/java/com/amalitech/training/dua/config/TallyConfig.java), [GeneratorConfig](src/main/java/com/amalitech/training/dua/tools/GeneratorConfig.java) | Hold application defaults and generator-only settings separately. |
| [TallyService](src/main/java/com/amalitech/training/dua/service/TallyService.java), [ManifestProcessor](src/main/java/com/amalitech/training/dua/service/ManifestProcessor.java) | Coordinate parallel manifest work and return one isolated result per file. |
| [ManifestRepository](src/main/java/com/amalitech/training/dua/repository/ManifestRepository.java), [FileManifestRepository](src/main/java/com/amalitech/training/dua/repository/FileManifestRepository.java) | Abstract manifest access and implement it with local files. |
| [ManifestLineParser](src/main/java/com/amalitech/training/dua/parser/ManifestLineParser.java) | Validate a line and turn it into a typed record, with file and line context for errors. |
| [ConsignmentType](src/main/java/com/amalitech/training/dua/domain/ConsignmentType.java), [DomesticConsignment](src/main/java/com/amalitech/training/dua/domain/DomesticConsignment.java), [ExportConsignment](src/main/java/com/amalitech/training/dua/domain/ExportConsignment.java), [ConsignmentTypes](src/main/java/com/amalitech/training/dua/domain/ConsignmentTypes.java) | Define the sealed consignment rules and map manifest codes to those rules. |
| [ManifestRecord](src/main/java/com/amalitech/training/dua/domain/ManifestRecord.java), [ManifestTally](src/main/java/com/amalitech/training/dua/domain/ManifestTally.java), [OverweightFlag](src/main/java/com/amalitech/training/dua/domain/OverweightFlag.java), [TallyResult](src/main/java/com/amalitech/training/dua/domain/TallyResult.java) | Represent validated rows and immutable per-file results; merge totals and deduplicated flags after workers finish. |
| [TallyReport](src/main/java/com/amalitech/training/dua/report/TallyReport.java) | Print the user-facing result in the established format. |
| [DataGenerator](src/main/java/com/amalitech/training/dua/tools/DataGenerator.java), [ExpectedAnswer](src/main/java/com/amalitech/training/dua/tools/ExpectedAnswer.java) | Generate sample manifests and serialize their expected totals and flags. |
| [StressRunner](src/main/java/com/amalitech/training/dua/tools/StressRunner.java), [CountingFileManifestRepository](src/main/java/com/amalitech/training/dua/tools/CountingFileManifestRepository.java) | Repeat and verify concurrent tallies; count reader opens and closes for evidence. |
| [MalformedManifestException](src/main/java/com/amalitech/training/dua/exception/MalformedManifestException.java), [ManifestReadException](src/main/java/com/amalitech/training/dua/exception/ManifestReadException.java), [NoManifestsFoundException](src/main/java/com/amalitech/training/dua/exception/NoManifestsFoundException.java), [TallyIncompleteException](src/main/java/com/amalitech/training/dua/exception/TallyIncompleteException.java) | Represent invalid input, read failures, missing manifests, and incomplete verification. |

## Verification results

The original harness produced wrong results in all three `stress 200 16` baseline runs.
After the final fixes, the same workload passed three times, followed by a larger
`stress 1000 16` run:

| Run | Wrong / correct | Worker failures or timeouts | Readers opened / closed | Elapsed |
| --- | --- | --- | --- | --- |
| Before: `stress 200 16`, run 1 | 200 / 0 | 8 crashed workers | 30,000 / 0 | 2.56 s |
| Before: `stress 200 16`, run 2 | 200 / 0 | 7 crashed workers | 30,000 / 0 | 2.82 s |
| Before: `stress 200 16`, run 3 | 200 / 0 | 9 crashed workers | 30,000 / 0 | 2.84 s |
| After: `stress 200 16`, run 1 | 0 / 200 | 0 | 30,000 / 30,000 | 3.84 s |
| After: `stress 200 16`, run 2 | 0 / 200 | 0 | 30,000 / 30,000 | 4.15 s |
| After: `stress 200 16`, run 3 | 0 / 200 | 0 | 30,000 / 30,000 | 3.55 s |
| After: `stress 200 1` | 0 / 200 | 0 | 30,000 / 30,000 | 5.73 s |
| After: `stress 200 8` | 0 / 200 | 0 | 30,000 / 30,000 | 3.27 s |
| After: `stress 1000 16` | 0 / 1,000 | 0 | 150,000 / 150,000 | 14.32 s |

Baseline outputs: [run 1](evidence/before-1.txt), [run 2](evidence/before-2.txt), and
[run 3](evidence/before-3.txt). Final outputs:
[200-run verification 1](evidence/final-stress-200-16-1.txt),
[200-run verification 2](evidence/final-stress-200-16-2.txt),
[200-run verification 3](evidence/final-stress-200-16-3.txt),
[single-thread control](evidence/final-stress-200-1.txt),
[8-thread control](evidence/final-stress-200-8.txt), and
[1000-run verification](evidence/final-stress-1000-16.txt).
The [final normal run](evidence/final-run.txt) reports 150 vessels, 191,802,923 kg, and
251 overweight containers. The report format, flag wording, totals, and limits are unchanged.
Flag examples appear in sorted manifest order, so repeated runs produce
the same examples.

The broken baseline is faster in some runs because crashed tasks abandon files and do less
work; a quicker incomplete answer is not a performance improvement. Timings vary with machine
and filesystem, so the control runs are evidence only for this environment, not a general
speed claim. Share-nothing preserves parallel workers and avoids synchronization.
The [invalid-argument check](evidence/step-F06-invalid-args.txt) confirms the CLI prints a
clear error and exits with status 1.

## Design decisions

- Each consignment type is a record permitted by the sealed `ConsignmentType` interface.
  Each type owns its limit and `isOverweight` rule. Because that method is abstract, a new
  permitted type cannot compile until it states its rule. The parser maps manifest codes
  through `ConsignmentTypes`; because the compiler cannot check that text registry,
  `ConsignmentTypesTest` guards registration and an unknown code fails with file and line
  context. The generator must be updated if sample data should include a future type.
- The diagnosis identified races in shared totals, the overweight counter, and flag
  collection. The tracker considered concurrent collections, but the implementation uses
  share-nothing workers instead: each `ManifestProcessor` builds a private `ManifestTally`,
  then `TallyService` merges completed results in sorted manifest order. This removes
  synchronization and contention while retaining parallel file processing. The merge sums
  duplicate vessel names, counts every overweight row, and deduplicates displayed flag
  messages exactly as before. It also makes the first five flag examples deterministic.
- `ManifestReadException` keeps a failed path and its I/O cause; checked
  `TallyIncompleteException` aggregates worker failures. `TallyService` observes every future
  and never returns a partial tally. It reports timeouts explicitly, and try-with-resources
  closes manifest readers on success and failure.
- Invalid input now fails with context: unknown types, malformed rows, nonpositive weights,
  empty manifest directories, and invalid command arguments do not produce a normal-looking
  tally. Valid sample data retains its original limits, totals, flag text, and report format.
- Manifests are decoded as UTF-8. Invalid byte sequences cause an I/O failure, are wrapped in
  `ManifestReadException`, and fail the run rather than being silently replaced.
- Bad data and an empty folder are caller errors surfaced as unchecked exceptions; file-read
  failures and incomplete tallies are checked exceptions the caller must handle. Unexpected
  exceptions outside the CLI's explicit error list still reach the JVM with a stack trace and
  a nonzero exit.
- The [Transhipment compile check](evidence/transhipment-compile-error.txt) confirms that a
  new permitted type without its required `isOverweight` implementation fails at compile time.
  The older [switch compile check](evidence/transhipment-switch-compile-error.txt) records the
  previous implementation and is superseded by the new check.

## Improvement beyond the brief

The stress harness now compares per-vessel totals and the exact set of flag messages,
not only aggregate totals and counts. This catches a bad vessel allocation or incorrect
container flag even if the grand total and number of flags happen to match. It also checks
reader counts, reports elapsed time, and exits nonzero on a mismatch. This gives the team a
more trustworthy regression check before relying on the tally for vessel clearance.

## Tests

Run the test suite with `mvn test` (or build and test with `mvn -q package`). The 12 JUnit
classes contain 48 passing tests; they use temporary files or small repository fakes.
The [mutation checks](evidence/mutation-checks.txt) show that boundary and merge tests fail
when their behavior is deliberately broken:

| Test class | Main coverage |
| --- | --- |
| [CommandTest](src/test/java/com/amalitech/training/dua/cli/CommandTest.java) | Supported and unknown commands; invalid stress arguments. |
| [GenerateCommandTest](src/test/java/com/amalitech/training/dua/cli/GenerateCommandTest.java) | Generation in a chosen directory without deleting unrelated logs. |
| [ManifestLineParserTest](src/test/java/com/amalitech/training/dua/parser/ManifestLineParserTest.java) | Valid records, malformed fields and weights, and rejection of unregistered `TRANSHIPMENT`. |
| [FileManifestRepositoryTest](src/test/java/com/amalitech/training/dua/repository/FileManifestRepositoryTest.java) | File ordering, reader closure, and failed opens. |
| [TallyServiceTest](src/test/java/com/amalitech/training/dua/service/TallyServiceTest.java) | Per-manifest merging, stable flag order, thresholds, empty input, worker errors, and timeouts. |
| [TallyResultMergeTest](src/test/java/com/amalitech/training/dua/domain/TallyResultMergeTest.java) | Vessel aggregation and duplicate-flag behavior. |
| [ConsignmentTypeTest](src/test/java/com/amalitech/training/dua/domain/ConsignmentTypeTest.java) | Per-type at-limit and one-over rule boundaries. |
| [TallyReportTest](src/test/java/com/amalitech/training/dua/report/TallyReportTest.java) | Stable report summary and flag format. |
| [ConsignmentTypesTest](src/test/java/com/amalitech/training/dua/domain/ConsignmentTypesTest.java) | Every permitted subtype is registered and unknown transhipment-style codes are rejected. |
| [ManifestRecordTest](src/test/java/com/amalitech/training/dua/domain/ManifestRecordTest.java) | Record invariants for blank fields and nonpositive weights. |
| [ExpectedAnswerTest](src/test/java/com/amalitech/training/dua/tools/ExpectedAnswerTest.java) | Expected-answer serialization and legacy-file rejection. |
| [StressRunnerTest](src/test/java/com/amalitech/training/dua/tools/StressRunnerTest.java) | Exact verification, mismatches, failures, and invalid run settings. |
