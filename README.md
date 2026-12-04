# Dua Timber Exporters: Daily Manifest Tally

Starter repository for the **Java Advanced** applied lab. Read the lab brief
alongside this repository; it explains the business, what you must deliver, and how
your work is assessed.

## What this is

This is the tally that reads the port's manifests, one per vessel, totals the weight loaded on each vessel and flags every container over its legal limit. It passes casual use, but under load it is unreliable: the totals are
sometimes wrong, now and then it crashes, and it leaks resources the longer it runs.
Your job is to work out why, fix it properly, and prove it is fixed, without changing
what it reports.

**Start here:** [Diagnosis](DIAGNOSIS.md) · [Project architecture](#project-architecture)
· [Class map](#class-and-component-map) · [Verification results](#verification-results)
· [Design decisions](#design-decisions) · [Tests](#tests) · [Improvement](#improvement-beyond-the-brief)

## Running it

You need JDK 21 and Maven. Sample data is already in `data/`.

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

Generation replaces `*.log` files in the chosen target directory. With no directory
argument, it uses `data/`.

## Project architecture

This is a small Java 21 command-line application. It reads local manifest files, parses
each line into a domain record, processes manifests concurrently, and prints a tally.
There is no database, web server, message broker, or external service.

<!-- Mermaid diagram checked: safe labels, quoted arrows, closed subgraphs, unique node IDs. -->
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
    Processor -->|"updates safely"| Result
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
applies the rules and updates the shared result. [TallyReport](src/main/java/com/amalitech/training/dua/report/TallyReport.java)
prints only after all worker tasks complete successfully.

### Class and component map

The diagram focuses on active classes and their dependencies. Arrows mean "uses", "creates",
"implements", or "produces", as stated on each link.

<!-- Mermaid diagram checked: safe labels, quoted arrows, closed subgraphs, unique node IDs. -->
~~~mermaid
flowchart LR
    subgraph Entry["Entry and configuration"]
        cBatch["BatchTally"]
        cCLI["CommandLine"]
        cCommand["Command"]
        cConfig["TallyConfig"]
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
    end

    cBatch -->|"launches"| cCLI
    cCLI -->|"parses command with"| cCommand
    cCLI -->|"reads settings from"| cConfig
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
    cProcessor -->|"updates"| cResult
    cParser -->|"resolves type with"| cRegistry
    cParser -->|"creates"| cRecord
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
~~~

### Class inventory

| Class or type | Responsibility |
| --- | --- |
| [BatchTally](src/main/java/BatchTally.java), [CommandLine](src/main/java/com/amalitech/training/dua/cli/CommandLine.java), [Command](src/main/java/com/amalitech/training/dua/cli/Command.java) | Launch the CLI and select the `run`, `generate`, or `stress` command. |
| [TallyConfig](src/main/java/com/amalitech/training/dua/config/TallyConfig.java) | Hold shared paths, generator bounds, and default run settings. |
| [TallyService](src/main/java/com/amalitech/training/dua/service/TallyService.java), [ManifestProcessor](src/main/java/com/amalitech/training/dua/service/ManifestProcessor.java) | Coordinate parallel manifest work and process each file's records. |
| [ManifestRepository](src/main/java/com/amalitech/training/dua/repository/ManifestRepository.java), [FileManifestRepository](src/main/java/com/amalitech/training/dua/repository/FileManifestRepository.java) | Abstract manifest access and implement it with local files. |
| [ManifestLineParser](src/main/java/com/amalitech/training/dua/parser/ManifestLineParser.java) | Validate a line and turn it into a typed record, with file and line context for errors. |
| [ConsignmentType](src/main/java/com/amalitech/training/dua/domain/ConsignmentType.java), [DomesticConsignment](src/main/java/com/amalitech/training/dua/domain/DomesticConsignment.java), [ExportConsignment](src/main/java/com/amalitech/training/dua/domain/ExportConsignment.java), [ConsignmentTypes](src/main/java/com/amalitech/training/dua/domain/ConsignmentTypes.java) | Define the sealed consignment rules and map manifest codes to those rules. |
| [ManifestRecord](src/main/java/com/amalitech/training/dua/domain/ManifestRecord.java), [TallyResult](src/main/java/com/amalitech/training/dua/domain/TallyResult.java) | Represent a parsed row and maintain thread-safe totals, counts, and flags. |
| [TallyReport](src/main/java/com/amalitech/training/dua/report/TallyReport.java) | Print the user-facing result in the established format. |
| [DataGenerator](src/main/java/com/amalitech/training/dua/tools/DataGenerator.java), [ExpectedAnswer](src/main/java/com/amalitech/training/dua/tools/ExpectedAnswer.java) | Generate sample manifests and serialize their expected totals and flags. |
| [StressRunner](src/main/java/com/amalitech/training/dua/tools/StressRunner.java), [CountingFileManifestRepository](src/main/java/com/amalitech/training/dua/tools/CountingFileManifestRepository.java) | Repeat and verify concurrent tallies; count reader opens and closes for evidence. |
| [MalformedManifestException](src/main/java/com/amalitech/training/dua/exception/MalformedManifestException.java), [NoManifestsFoundException](src/main/java/com/amalitech/training/dua/exception/NoManifestsFoundException.java), [TallyIncompleteException](src/main/java/com/amalitech/training/dua/exception/TallyIncompleteException.java) | Represent invalid input, missing manifests, and failed stress verification. |

Two source files, `OverweightFlag.java` and `ManifestReadException.java`, currently contain
only package declarations and are not used by the running application.

## Verification results

The original harness produced wrong results in all three `stress 200 16` baseline runs.
After the fixes, the same workload passed three times, followed by a larger `stress 1000 16`
run:

| Run | Wrong / correct | Worker failures or timeouts | Readers opened / closed |
| --- | --- | --- | --- |
| Before: `stress 200 16`, run 1 | 200 / 0 | 8 crashed workers | 30,000 / 0 |
| Before: `stress 200 16`, run 2 | 200 / 0 | 7 crashed workers | 30,000 / 0 |
| Before: `stress 200 16`, run 3 | 200 / 0 | 9 crashed workers | 30,000 / 0 |
| After: `stress 200 16`, run 1 | 0 / 200 | 0 | 30,000 / 30,000 |
| After: `stress 200 16`, run 2 | 0 / 200 | 0 | 30,000 / 30,000 |
| After: `stress 200 16`, run 3 | 0 / 200 | 0 | 30,000 / 30,000 |
| After: `stress 1000 16` | 0 / 1,000 | 0 | 150,000 / 150,000 |

Baseline outputs: [run 1](evidence/before-1.txt), [run 2](evidence/before-2.txt), and
[run 3](evidence/before-3.txt). Final outputs: [200-run verification 1](evidence/after-stress-harness-200-16.txt),
[200-run verification 2](evidence/after-final-stress-200-16-2.txt),
[200-run verification 3](evidence/after-final-stress-200-16-3.txt), and
[1000-run verification](evidence/after-final-stress-1000-16.txt).
The [final normal run](evidence/after-run.txt) reports 150 vessels, 191,802,923 kg, and
251 overweight containers. The report format and warning wording are unchanged.

## Design decisions

- Each consignment type is a record permitted by the sealed `ConsignmentType` interface;
  the parser maps manifest codes to those types, and `ManifestProcessor` uses an exhaustive
  switch with no `default`. A new permitted type that is not handled makes compilation fail
  at that switch, instead of falling through silently. The parser also rejects an unregistered
  manifest code with file and line context. The generator and tests must be updated if sample
  data should include the new type.
- Parallel workers update vessel totals atomically with `ConcurrentHashMap.merge`, use
  `LongAdder` for the frequently updated overweight count, and collect warnings in a
  concurrent set. This avoids serializing every update behind one lock. `TallyService`
  observes each `Future` and the executor's termination result so worker errors and timeouts
  cannot be mistaken for a complete tally; try-with-resources closes manifest readers on
  success and failure.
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

Run the test suite with `mvn test` (or build and test with `mvn -q package`). The eight
JUnit classes contain 29 test cases and use temporary files or small repository fakes:

| Test class | Main coverage |
| --- | --- |
| [CommandTest](src/test/java/com/amalitech/training/dua/cli/CommandTest.java) | Supported and unknown command names. |
| [GenerateCommandTest](src/test/java/com/amalitech/training/dua/cli/GenerateCommandTest.java) | Generation in a chosen directory without deleting non-log files. |
| [ManifestLineParserTest](src/test/java/com/amalitech/training/dua/parser/ManifestLineParserTest.java) | Valid records, malformed fields and weights, and rejection of unregistered `TRANSHIPMENT`. |
| [FileManifestRepositoryTest](src/test/java/com/amalitech/training/dua/repository/FileManifestRepositoryTest.java) | File ordering, reader closure, and failed opens. |
| [TallyServiceTest](src/test/java/com/amalitech/training/dua/service/TallyServiceTest.java) | Concurrent totals, thresholds, empty input, worker errors, and timeouts. |
| [TallyReportTest](src/test/java/com/amalitech/training/dua/report/TallyReportTest.java) | Stable report summary and warning format. |
| [ExpectedAnswerTest](src/test/java/com/amalitech/training/dua/tools/ExpectedAnswerTest.java) | Expected-answer serialization and legacy-file rejection. |
| [StressRunnerTest](src/test/java/com/amalitech/training/dua/tools/StressRunnerTest.java) | Exact verification, mismatches, failures, and invalid run settings. |

`TRANSHIPMENT` is a future type, so there is no positive tally test for its weight rules yet.
The current tests verify it is rejected until registered; the saved compiler check verifies
that a newly permitted type cannot be omitted from the processing switch.
