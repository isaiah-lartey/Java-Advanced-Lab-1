# Dua Timber Exporters: Daily Manifest Tally

Starter repository for the **Java Advanced** applied lab. Read the lab brief
alongside this repository; it explains the business, what you must deliver, and how
your work is assessed.

## What this is

This is the tally that reads the port's manifests, one per vessel, totals the weight loaded on each vessel and flags every container over its legal limit. It passes casual use, but under load it is unreliable: the totals are
sometimes wrong, now and then it crashes, and it leaks resources the longer it runs.
Your job is to work out why, fix it properly, and prove it is fixed without changing
the totals, flag content, or report format. Warning examples are now ordered consistently.

**Start here:** [Diagnosis](DIAGNOSIS.md) · [Project architecture](#project-architecture)
· [Class map](#class-and-component-map) · [Verification results](#verification-results)
· [Design decisions](#design-decisions) · [Tests](#tests) · [Improvement](#improvement-beyond-the-brief)
· [Architecture diagram](.github/modernize/assessment/engines/facts/architecture-diagram.md)

## Running it

You need JDK 21 or newer and Maven. Sample data is already in `data/`.

```powershell
# Compile the application and run its JUnit tests
mvn -q package

# Run the tally once
java -cp target/classes BatchTally run

# Compare repeated concurrent runs with the generated answer
java -cp target/classes BatchTally stress
java -cp target/classes BatchTally stress 500 8
```

`stress` reports mismatches, elapsed time, and reader counts. A mismatch causes a
nonzero process exit. Run it before and after the fixes to capture evidence.

To generate sample data in a separate directory, pass that directory explicitly:

```powershell
java -cp target/classes BatchTally generate C:\temp\dua-sample
```

Generation replaces only its own `VESSEL_*_manifest.log` files in the chosen target
directory, leaving unrelated files untouched. With no directory argument, it uses `data/`.

## Project architecture

This is a small Java command-line application targeting Java 21. It reads local manifest files, parses
each line into a domain record, processes manifests concurrently, and prints a tally.
There is no database, web server, message broker, or external service.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
~~~mermaid
flowchart TD
    subgraph UserLayer["Operator and command line"]
        Operator["Operator or CI"]
        Launcher["BatchTally launcher"]
        CLI["CommandLine"]
    end
    subgraph AppLayer["Tally application"]
        Service["TallyService"]
        Processor["ManifestProcessor"]
        Parser["ManifestLineParser"]
        PartTally["ManifestTally"]
        Result["TallyResult"]
        Report["TallyReport"]
    end
    subgraph FileLayer["Local files"]
        Manifests["Vessel manifest files"]
        ExpectedFile["EXPECTED.txt"]
    end
    subgraph ToolLayer["Developer tools"]
        Generator["DataGenerator"]
        Stress["StressRunner"]
        ReaderMetrics["CountingFileManifestRepository"]
    end

    Operator -->|"runs command"| Launcher
    Launcher -->|"delegates arguments"| CLI
    CLI -->|"runs tally"| Service
    Service -->|"submits each manifest"| Processor
    Processor -->|"parses each line"| Parser
    Processor -->|"returns private result"| PartTally
    Service -->|"merges in sorted file order"| Result
    Service -->|"returns complete result"| Report
    Service -->|"reads through repository"| Manifests
    Generator -->|"creates sample data"| Manifests
    Generator -->|"writes expected answer"| ExpectedFile
    CLI -->|"runs repeated checks"| Stress
    Stress -->|"tallies and compares"| Service
    Stress -->|"loads expected values"| ExpectedFile
    Stress -->|"counts open and close events"| ReaderMetrics
~~~

### Technology stack

| Layer | Technology | Version | Purpose |
| --- | --- | --- | --- |
| Runtime | Java | 21 language release | CLI application and concurrent manifest processing |
| Test runtime | OpenJDK | 25.0.5 | Local validation runtime |
| Build | Maven | Not pinned | Compile, package, and run tests |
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

The diagram focuses on active classes and their dependencies. Arrows mean "uses", "creates",
"implements", or "produces", as stated on each link.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs are id["label"], arrows are -->|"label"|, all subgraphs closed by end, ids unique -->
~~~mermaid
flowchart LR
    subgraph Entry["Entry and configuration"]
        cBatch["BatchTally"]
        cCLI["CommandLine"]
        cCommand["Command"]
        cConfig["TallyConfig"]
        cGeneratorConfig["GeneratorConfig"]
    end
    subgraph Processing["Manifest processing"]
        cService["TallyService"]
        cProcessor["ManifestProcessor"]
        cRepository["ManifestRepository"]
        cFileRepository["FileManifestRepository"]
        cParser["ManifestLineParser"]
    end
    subgraph Domain["Domain model"]
        cType["ConsignmentType"]
        cDomestic["DomesticConsignment"]
        cExport["ExportConsignment"]
        cRegistry["ConsignmentTypes"]
        cRecord["ManifestRecord"]
        cPartTally["ManifestTally"]
        cFlag["OverweightFlag"]
        cResult["TallyResult"]
    end
    subgraph Output["Reporting"]
        cReport["TallyReport"]
    end
    subgraph Tools["Generation and verification"]
        cGenerator["DataGenerator"]
        cExpected["ExpectedAnswer"]
        cStress["StressRunner"]
        cCountingRepository["CountingFileManifestRepository"]
    end
    subgraph Failures["Reported failures"]
        cMalformed["MalformedManifestException"]
        cEmpty["NoManifestsFoundException"]
        cIncomplete["TallyIncompleteException"]
        cReadFailure["ManifestReadException"]
    end

    cBatch -->|"launches"| cCLI
    cCLI -->|"parses command with"| cCommand
    cCLI -->|"reads settings from"| cConfig
    cCLI -->|"uses generator settings"| cGeneratorConfig
    cCLI -->|"starts parallel work"| cService
    cCLI -->|"prints result with"| cReport
    cCLI -->|"can invoke"| cGenerator
    cCLI -->|"can invoke"| cStress
    cService -->|"uses"| cRepository
    cService -->|"creates processor"| cProcessor
    cService -->|"returns"| cResult
    cFileRepository -->|"implements"| cRepository
    cProcessor -->|"reads lines through"| cRepository
    cProcessor -->|"parses with"| cParser
    cProcessor -->|"returns"| cPartTally
    cService -->|"merges in manifest order"| cResult
    cParser -->|"resolves type with"| cRegistry
    cParser -->|"creates"| cRecord
    cProcessor -->|"creates"| cFlag
    cRegistry -->|"returns"| cType
    cDomestic -->|"implements"| cType
    cExport -->|"implements"| cType
    cRecord -->|"contains"| cType
    cGenerator -->|"creates"| cDomestic
    cGenerator -->|"creates"| cExport
    cGenerator -->|"writes answer through"| cExpected
    cStress -->|"runs repeatedly through"| cService
    cStress -->|"compares against"| cExpected
    cCountingRepository -->|"extends"| cFileRepository
    cStress -->|"uses reader metrics from"| cCountingRepository
    cReport -->|"reads summary from"| cResult
    cParser -->|"raises"| cMalformed
    cService -->|"raises when input is empty"| cEmpty
    cStress -->|"raises on verification mismatch"| cIncomplete
    cProcessor -->|"reports read failure"| cReadFailure
~~~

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
After the fixes, the same workload passed three times, followed by a larger `stress 1000 16`
run:

| Run | Wrong / correct | Worker failures or timeouts | Readers opened / closed | Elapsed |
| --- | --- | --- | --- | --- |
| Before: `stress 200 16`, run 1 | 200 / 0 | 8 crashed workers | 30,000 / 0 | 2.56 s |
| Before: `stress 200 16`, run 2 | 200 / 0 | 7 crashed workers | 30,000 / 0 | 2.82 s |
| Before: `stress 200 16`, run 3 | 200 / 0 | 9 crashed workers | 30,000 / 0 | 2.84 s |
| After: `stress 200 16`, run 1 | 0 / 200 | 0 | 30,000 / 30,000 | 4.17 s |
| After: `stress 200 16`, run 2 | 0 / 200 | 0 | 30,000 / 30,000 | 3.27 s |
| After: `stress 200 16`, run 3 | 0 / 200 | 0 | 30,000 / 30,000 | 3.39 s |
| After: `stress 200 1` | 0 / 200 | 0 | 30,000 / 30,000 | 7.09 s |
| After: `stress 200 8` | 0 / 200 | 0 | 30,000 / 30,000 | 4.54 s |
| After: `stress 1000 16` | 0 / 1,000 | 0 | 150,000 / 150,000 | 31.93 s |

Baseline outputs: [run 1](evidence/before-1.txt), [run 2](evidence/before-2.txt), and
[run 3](evidence/before-3.txt). Final outputs: [200-run verification 1](evidence/after-share-nothing-200-16-1.txt),
[200-run verification 2](evidence/after-share-nothing-200-16-2.txt),
[200-run verification 3](evidence/after-share-nothing-200-16-3.txt), and
[1000-run verification](evidence/after-share-nothing-1000-16.txt).
The [final normal run](evidence/after-run.txt) reports 150 vessels, 191,802,923 kg, and
251 overweight containers. The report format, warning wording, totals, and limits are
unchanged. Warning examples now appear in sorted manifest order, so repeated runs produce
the same examples.

Evidence from the share-nothing implementation: [200 runs, 16 threads - 1](evidence/after-share-nothing-200-16-1.txt),
[run 2](evidence/after-share-nothing-200-16-2.txt), [run 3](evidence/after-share-nothing-200-16-3.txt),
[single-thread control](evidence/after-control-1thread.txt), and
[8-thread control](evidence/after-8threads.txt). The 1-thread run took 7,092 ms and the 8-thread run took 4,539 ms, showing the fix retains
parallelism.
The [invalid-argument check](evidence/step-F06-invalid-args.txt) also confirms the CLI prints a
clear error and exits with status 1 instead of emitting a Java stack trace.

## Design decisions

- Each consignment type is a record permitted by the sealed `ConsignmentType` interface;
  the parser maps manifest codes to those types, and `ManifestProcessor` uses an exhaustive
  switch with no `default`. A new permitted type that is not handled makes compilation fail
  at that switch, instead of falling through silently. The parser also rejects an unregistered
  manifest code with file and line context. The generator and tests must be updated if sample
  data should include the new type.
- The diagnosis identified races in shared totals, the overweight counter, and warning
  collection. The tracker considered concurrent collections, but the implementation uses
  share-nothing workers instead: each `ManifestProcessor` builds a private `ManifestTally`,
  then `TallyService` merges completed results in sorted manifest order. This removes
  synchronization and contention while retaining parallel file processing. The merge sums
  duplicate vessel names, counts every overweight row, and deduplicates displayed flag
  messages exactly as before. It also makes the first five warning examples deterministic.
- `ManifestReadException` keeps a failed path and its I/O cause; checked
  `TallyIncompleteException` aggregates worker failures. `TallyService` observes every future
  and never returns a partial tally. It reports timeouts explicitly, and try-with-resources
  closes manifest readers on success and failure.
- Invalid input now fails with context: unknown types, malformed rows, nonpositive weights,
  empty manifest directories, and invalid command arguments do not produce a normal-looking
  tally. Valid sample data retains its original limits, totals, flag text, and report format.
- This is a deliberate trade-off against strict, plugin-style OCP. Adding a consignment
  requires changing the sealed permits list, the code registry, and the exhaustive processing
  switch. The benefit is a compiler-enforced closed set of business rules: missing processing
  logic is caught during compilation. The registry is not compiler-exhaustive, but a missing
  registration fails loudly as an unknown type rather than silently dropping a container.
  A polymorphic rule method would be closer to textbook OCP, but would not provide the
  exhaustive-switch compile check this lab explicitly asks for. If types later become
  independently supplied plugins, revisit this trade-off and use an extension-oriented
  strategy registry instead.
- The new [Transhipment compile check](evidence/transhipment-switch-compile-error.txt)
  confirms that adding a permitted type without adding its processing case fails at compile
  time rather than silently dropping the record.

## Improvement beyond the brief

The stress harness now compares per-vessel totals and the exact set of warning messages,
not only aggregate totals and counts. This catches a bad vessel allocation or incorrect
container flag even if the grand total and number of flags happen to match. It also checks
reader counts, reports elapsed time, and exits nonzero on a mismatch. This gives the team a
more trustworthy regression check before relying on the tally for vessel clearance.

## Tests

Run the test suite with `mvn test` (or build and test with `mvn -q package`). The 11
JUnit classes contain 37 test cases and use temporary files or small repository fakes:

| Test class | Main coverage |
| --- | --- |
| [CommandTest](src/test/java/com/amalitech/training/dua/cli/CommandTest.java) | Supported and unknown commands; invalid stress arguments. |
| [GenerateCommandTest](src/test/java/com/amalitech/training/dua/cli/GenerateCommandTest.java) | Generation in a chosen directory without deleting unrelated logs. |
| [ManifestLineParserTest](src/test/java/com/amalitech/training/dua/parser/ManifestLineParserTest.java) | Valid records, malformed fields and weights, and rejection of unregistered `TRANSHIPMENT`. |
| [FileManifestRepositoryTest](src/test/java/com/amalitech/training/dua/repository/FileManifestRepositoryTest.java) | File ordering, reader closure, and failed opens. |
| [TallyServiceTest](src/test/java/com/amalitech/training/dua/service/TallyServiceTest.java) | Per-manifest merging, stable warning order, thresholds, empty input, worker errors, and timeouts. |
| [TallyResultMergeTest](src/test/java/com/amalitech/training/dua/domain/TallyResultMergeTest.java) | Vessel aggregation and duplicate-flag behavior. |
| [TallyReportTest](src/test/java/com/amalitech/training/dua/report/TallyReportTest.java) | Stable report summary and warning format. |
| [ConsignmentTypesTest](src/test/java/com/amalitech/training/dua/domain/ConsignmentTypesTest.java) | Every permitted subtype is registered and unknown transhipment-style codes are rejected. |
| [ManifestRecordTest](src/test/java/com/amalitech/training/dua/domain/ManifestRecordTest.java) | Record invariants for blank fields and nonpositive weights. |
| [ExpectedAnswerTest](src/test/java/com/amalitech/training/dua/tools/ExpectedAnswerTest.java) | Expected-answer serialization and legacy-file rejection. |
| [StressRunnerTest](src/test/java/com/amalitech/training/dua/tools/StressRunnerTest.java) | Exact verification, mismatches, failures, and invalid run settings. |

`TRANSHIPMENT` is a future type, so there is no positive tally test for its weight rules yet.
The current tests verify it is rejected until registered; the saved compiler check verifies
that a newly permitted type cannot be omitted from the processing switch.
