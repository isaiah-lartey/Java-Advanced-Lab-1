# Diagnosis: Dua Timber Exporters Batch Tally

Code links point to [`BatchTally.java` at the starter commit `864608e`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java).
Evidence links point to the [baseline evidence commit `8ad0d64`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/commit/8ad0d64).

## 1. Summary

The tally gives the right answer when one thread runs it and a wrong answer when many do.
Sixteen workers write into three shared objects (a `HashMap`, a plain `long` and an
`ArrayList`) with no coordination, so totals, the overweight count and the overweight flags
all go wrong, and the errors are different every run. Worse, a worker that dies is never
reported, and the unread part of its file is simply missing from the result. Separately,
every log reader is opened and never closed, and any consignment type other than `DOMESTIC`
or `EXPORT` is dropped without a trace.

Nothing in the program tells the clerk that a result is incomplete. That is why the clerks
went back to checking by hand.

The most dangerous problems are the first three defects below. They are all ways for an
overweight container to be missed with no warning. [Section 3](#3-most-dangerous-problem)
explains why.

## 2. Defects, ranked by business impact

Ranking is by business risk first and relevance to the brief second. It is not the order the
fixes are made in. Tiers: **T1** a container can be missed with no warning, **T2** the
reported numbers are wrong, **T3** the system fails or cannot be trusted, **T4** the code is
hard to change safely.

### #1. Lost flags and abandoned files
- **Where:** [`addWarning`, L67-73](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L67-L73); field [`warnings`, L21](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L21). Tier T1.
- **Symptom:** `ConcurrentModificationException` in some worker threads. Without a crash,
  fewer overweight flags than overweight containers (240 flags against 251 containers, with a
  correct total, in one run of [`before-2.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-2.txt)).
- **Root cause:** `addWarning` loops over the `ArrayList` to look for a duplicate, then adds.
  While one thread is inside that loop, another calls `add`, which changes the list's
  modification count. The loop's iterator checks that count on every step and throws. Two
  plain `add` calls at once can also overwrite each other and lose an element. The exception
  is not an `IOException`, so it escapes [`processFile`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L62-L64)
  (which only catches `IOException`), ends that task, and every record after it in that file is never read.
- **Why intermittent / load-only / deterministic:** Intermittent and load-only. It needs
  one thread to be iterating at the exact moment another adds. The loop scans the whole
  list on every call, so the window grows with the list, which makes collisions more likely
  late in a run. With 1 thread there is no second writer, so it never happens ([E3](#e3-control-runs-1-and-2-threads)).
- **Business risk:** An overweight container is not flagged, or part of a manifest is never
  examined, and the report shows no sign of it. See [section 3](#3-most-dangerous-problem).
- **Fix and why this tool:** Replace the list-plus-scan with a concurrent set
  (`ConcurrentHashMap.newKeySet()`), where `add` is atomic and already ignores duplicates.
  This also removes the O(n²) scan. Rejected: `Collections.synchronizedList`, because a
  thread-safe list still has a race between "check" and "add" and keeps the scan; and
  `synchronized` around the whole method, which serialises the workers.
- **Evidence:** [E1](#e1-single-normal-run), [E2](#e2-stress-200-runs-on-16-threads).

```mermaid
sequenceDiagram
    participant A as Worker A
    participant L as warnings (ArrayList)
    participant B as Worker B
    A->>L: iterate to look for duplicate (L69)
    B->>L: add(msg) (L72)
    Note over L: modCount changes
    A->>L: next element
    L-->>A: ConcurrentModificationException
    Note over A: task ends, rest of file never read
```

### #2. Task failures and timeouts are invisible
- **Where:** [`tally`, L77-80](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L77-L80); [`stress`, L150-151 and L159](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L150-L159). Tier T1.
- **Symptom:** Stack traces on stderr and a normal-looking report. The stack traces name
  threads up to `pool-1-thread-21` in a pool of 8, which is the pool quietly replacing
  dead workers ([`before-run.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-run.txt)).
- **Root cause:** `pool.execute(...)` runs a task whose exceptions have nowhere to go, so
  the thread's uncaught-exception handler prints the trace, the thread dies, and the pool
  starts a new one. `tally` never learns that a task failed. Also, `awaitTermination` returns
  `false` if the minute runs out, and the code ignores the result and sums whatever is in
  the map while workers may still be writing.
- **Why intermittent / load-only / deterministic:** Intermittent, because it is triggered by
  defects #1 and #3 and by bad input. The timeout case is load-only: it never fires on a quiet day.
- **Business risk:** Lets every other failure go unnoticed. Partial results are reported as
  final.
- **Fix and why this tool:** Use `submit` (or `invokeAll`) and call `Future.get()` on every
  task so an `ExecutionException` reaches `tally`'s caller, and treat a `false` from
  `awaitTermination` as a failure. Rejected: a catch-and-print inside the task, which is
  the original mistake again.
- **Evidence:** [E2](#e2-stress-200-runs-on-16-threads) (crash counts 8, 7 and 9, none reported to the caller).

```mermaid
flowchart LR
    task["task throws<br/>(any RuntimeException)"] --> ex["pool.execute (L78)"]
    ex --> h["uncaught handler<br/>prints trace to stderr"]
    h --> d["worker thread dies"]
    d --> n["pool starts a replacement<br/>(thread-21 in a pool of 8)"]
    n --> r["tally() sums what is left<br/>and reports success"]
```

### #3. Read errors are printed and swallowed
- **Where:** [`processFile`, L62-64](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L62-L64). Tier T1.
- **Symptom:** A line such as `could not read <file>` on the console, and a vessel missing
  from the totals.
- **Root cause:** `catch (IOException e)` prints and returns normally, so the caller sees a
  completed task. The message goes to standard output where nobody reads it, and the file
  contributes nothing to the result.
- **Why intermittent / load-only / deterministic:** Depends on the file. It is deterministic
  for a missing or locked file, and load-dependent when [#8](#8-file-handles-leak) exhausts
  file handles and the open fails.
- **Business risk:** A whole vessel's manifest silently drops out of the tally.
- **Fix and why this tool:** Let the `IOException` propagate (wrapped as `UncheckedIOException`
  inside a task) so it surfaces through the `Future` from [#2](#2-task-failures-and-timeouts-are-invisible),
  with the file name in the message. Rejected: logging and continuing.
- **Evidence:** The sample data never triggers it, so the baseline runs show no such message. It is
  read directly from the code (L62-64) and is the second half of the chain in [#8](#8-file-handles-leak).

### #4. Unknown consignment types are silently dropped
- **Where:** [`processFile`, L46-60](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L46-L60) (type is a `String` in an `if / else if` chain). Tier T1.
- **Symptom:** A line with any type other than the exact words `DOMESTIC` or `EXPORT`
  (`Export`, ` EXPORT`, `TRANSHIPMENT`) adds nothing to the total, raises no flag and prints nothing.
- **Root cause:** The type is free text, and the chain has no `else`, so an unmatched value
  falls through. The compiler cannot tell a missing case from an intended one.
- **Why intermittent / load-only / deterministic:** Deterministic, and latent: the sample data
  has only two types, so it has never fired.
- **Business risk:** Next quarter the company adds transhipment loads. Every transhipment
  container would be missed with no warning, which is the scenario the operations lead
  said he wants to avoid.
- **Fix and why this tool:** Model consignment types as a `sealed interface` with one record per
  type, each carrying its own limit and label, and select behaviour with a `switch` that has
  no `default`. Adding a type then fails to compile everywhere it is not handled. Rejected:
  an `enum` plus a `default -> throw`, which only fails at run time; and keeping the chain
  with an `else` branch that throws, for the same reason.
- **Evidence:** Read directly from the code (L46-60). The sample data has only the two known types, so the baseline runs do not show it.

### #5. Input validation gaps
- **Where:** [`processFile`, L43-47](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L43-L47); [`runOnce`, L86-88](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L86-L88) and [`listData`, L103-110](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L103-L110); [`main`, L28-33](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L28-L33). Tier T1/T2.
- **Symptom:** None in the sample data. Four separate gaps:
  1. A short, blank or non-numeric line throws `ArrayIndexOutOfBoundsException` or
     `NumberFormatException` and ends the task, losing the rest of the file.
  2. An empty or missing data folder prints `0 vessels loaded, 0 kg in total`, which looks
     like a quiet day.
  3. A weight of zero or a negative number is accepted.
  4. Any unknown command (`stres`) falls into `default` and runs the job.
- **Root cause:** Input is trusted, parsed inline, and never checked at the boundary.
- **Why intermittent / load-only / deterministic:** Deterministic: the same bad input always
  does the same thing. It is invisible today only because the data is clean.
- **Business risk:** A single bad line can hide the rest of a vessel's containers
  ([#1](#1-lost-flags-and-abandoned-files) and [#2](#2-task-failures-and-timeouts-are-invisible)
  make it silent), and an empty folder is read as a clean day.
- **Fix and why this tool:** Parse into a small value object at the boundary and fail loudly
  with the file name and line number. Treat "no manifests found" as an error. Reject unknown
  commands. Rejected: skipping bad lines quietly, which is the original mistake again.
- **Evidence:** Read directly from the code. The sample data is clean, so the baseline runs do not show it.

### #6. Shared HashMap corrupts totals
- **Where:** field [`totals`, L19](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L19); writes at [L49 and L55](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L49). Tier T2.
- **Symptom:** Wrong grand total, and vessel counts that are wrong: 153
  reported with 150 files, and totals with vessels missing (182,515,346 kg instead of
  191,802,923 in one run, [`before-run.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-run.txt)).
- **Root cause:** `HashMap` is not thread-safe. Concurrent structural changes (a resize while
  another `put`) can lose entries, create duplicates or corrupt the table. Separately,
  `getOrDefault` followed by `put` is read, add, write: if two files ever name the same
  vessel, one update overwrites the other. The vessel comes from [the line (L44)](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L44), not from the
  file name, so that assumption cannot be relied on. The comment on [L18](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L18) is the trap: `final`
  stops reassignment of the reference, not changes to the object.
- **Why intermittent / load-only / deterministic:** Intermittent and load-only. It needs two
  threads inside the map at the same moment.
- **Business risk:** Totals reported to the port are wrong without any visible error.
- **Fix and why this tool:** `ConcurrentHashMap` with `merge(vessel, weight, Long::sum)`, which
  does the read-add-write as one atomic step per key and stays correct even if two files share a
  vessel. Rejected: `synchronized` on every access (correct but serialises the workers), and
  `Collections.synchronizedMap` (each call is safe, but `getOrDefault` then `put` is still two calls).
  A share-nothing design, where each task returns its own result and one thread combines them, is the
  alternative that would remove the shared state completely.
- **Evidence:** [E1](#e1-single-normal-run), [E2](#e2-stress-200-runs-on-16-threads).

### #7. Racy overweight counter
- **Where:** field [`overweightContainers`, L20](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L20); increments at [L51 and L57](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L51). Tier T2.
- **Symptom:** Overweight count of 250 when the correct value is 251; 238 in the normal run ([E1](#e1-single-normal-run)).
- **Root cause:** `x = x + 1` is three steps (read, add, write). Two threads can both read 250,
  both write 251, and one increment is lost.
- **Why intermittent / load-only / deterministic:** Intermittent and load-only, as for #6.
- **Business risk:** The headline count the clerk reads is wrong, even when the flags are right.
- **Fix and why this tool:** A `LongAdder` (or `AtomicLong`), which makes the increment one
  indivisible step. `LongAdder` suits many writers and one read at the end. Rejected: `volatile`,
  which fixes visibility but not the lost update.
- **Evidence:** [E1](#e1-single-normal-run), [E2](#e2-stress-200-runs-on-16-threads).

```mermaid
sequenceDiagram
    participant A as Worker A
    participant V as overweightContainers
    participant B as Worker B
    A->>V: read 250
    B->>V: read 250
    A->>V: write 251
    B->>V: write 251
    Note over V: two containers counted, value is 251 not 252
```

### #8. File handles leak
- **Where:** [`processFile`, L40](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L40); [`openLog`, L93-101](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L93-L101). Tier T3.
- **Symptom:** `log readers opened: 30000, closed: 0` after 200 runs, even with 1 thread (15000 / 0).
- **Root cause:** The reader is opened and nothing calls `close()`, even on the normal path.
  If parsing throws, it is not closed either. Also, [`READERS_OPENED` is incremented before the
  open succeeds (L94)](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L94), so the counter can count a reader that never existed.
- **Why intermittent / load-only / deterministic:** Deterministic: 150 files times the number
  of runs, every time. It only becomes a visible failure when the process runs out of handles,
  which is why the brief describes it as happening "after processing enough manifests".
- **Business risk:** An outage on a busy day, and it feeds [#3](#3-read-errors-are-printed-and-swallowed):
  once the open fails with an `IOException` the file is swallowed.
- **Fix and why this tool:** Try-with-resources, which closes on every path including exceptions.
  Move the counter increment to after a successful open. Rejected: an explicit `finally { close() }`,
  which is easier to get wrong.
- **Evidence:** [E2](#e2-stress-200-runs-on-16-threads), [E3](#e3-control-runs-1-and-2-threads).

```mermaid
flowchart LR
    f["150 files per run"] --> o["openLog (L40)<br/>OS hands out a handle"]
    o --> n["nothing calls close()"]
    n --> g["handles pile up<br/>opened 30000, closed 0"]
    g --> x["open fails with IOException"]
    x --> s["caught and printed (L62-64)<br/>vessel silently missing (#3)"]
```

### #9. Harness cannot prove correctness
- **Where:** [`stress`, L146-171](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L146-L171). Tier T3.
- **Symptom:** The harness can report "correct" for output that is wrong in ways it does not look at.
- **Root cause:**
  1. It compares only [the grand total, the overweight count and the number of flags (L160)](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L160).
     Weight credited to the wrong vessel, or flag text that is wrong, would pass.
  2. It counts crashes through [the default uncaught-exception handler (L151)](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L151). Once failures
     travel through `Future`, they no longer reach that handler, so the crash count would read 0
     even if tasks failed. Some baseline rows (a deficit smaller than one vessel, no crash flagged)
     suggest it already misses some crashes. I have not confirmed why.
  3. It prints no timing, so a fix that serialised everything would look the same.
  4. It always exits with status 0, so a build cannot fail on it. The handler is also set globally and never restored.
  5. [`EXPECTED.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/data/EXPECTED.txt) is a bare comma-separated string shared by two methods.
- **Why intermittent / load-only / deterministic:** Deterministic: it is a gap in what is checked.
- **Business risk:** The evidence that a fix works would be weaker than it appears.
- **Fix and why this tool:** Compare per-vessel totals and the exact set of flag messages, count
  failures from the `Future`s, print elapsed time, and exit non-zero on any mismatch.
- **Evidence:** Read directly from the code. The baseline rows with no crash flagged are in [`before-3.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-3.txt).

### #10. No tests
- **Where:** whole project; [`pom.xml`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/pom.xml) has no test dependency. Tier T3.
- **Symptom:** Nothing stops a later change from reintroducing a bug.
- **Root cause:** Behaviour is only checked by the manual stress run.
- **Why intermittent / load-only / deterministic:** Deterministic.
- **Business risk:** The new transhipment type could bring back silent drops.
- **Fix and why this tool:** A few small tests with real assertions on one type's limit, an unknown
  type, a bad line and a read failure. Each must fail if the behaviour it guards is broken.
- **Evidence:** The repository has no test directory at the starter commit.

### #11. Duplicated limits and magic numbers
- **Where:** limits and wording at [L50, L52, L56, L58](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L50), repeated in `generate` at [L128 and L133-134](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L128); `8` at [L87](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L87), one minute at [L80](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L80), `p[0]` to `p[3]` at [L44-47](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L44-L47), `16000` and `10600` at [L127](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L127). Tier T3.
- **Symptom:** None today.
- **Root cause:** The same rule is written in two places and the two copies are not linked.
- **Why intermittent / load-only / deterministic:** Deterministic, and latent.
- **Business risk:** If a limit changes in one copy only, `generate` produces an answer key that
  disagrees with the program, or the program flags differently from what the clerks expect.
- **Fix and why this tool:** One source of truth per consignment type (the same record as in [#4](#4-unknown-consignment-types-are-silently-dropped)),
  with named constants for the rest.
- **Evidence:** Read directly from the code at the lines above.

### #12. Generate deletes logs in a hardcoded folder
- **Where:** [`DATA`, L16](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L16); [`generate`, L113-117](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L113-L117). Tier T3.
- **Symptom:** None, unless run in the wrong place.
- **Root cause:** `generate` deletes every `*.log` in a fixed relative path before writing, and
  the path cannot be changed for tests.
- **Why intermittent / load-only / deterministic:** Deterministic.
- **Business risk:** Running it where real manifests live destroys them.
- **Fix and why this tool:** Take the data directory as a parameter so tests use a temporary folder.
- **Evidence:** Read directly from the code at the lines above.

### #13. processFile does six jobs
- **Where:** [`processFile`, L38-65](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L38-L65); [fields, L19-21](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L19-L21). Tier T4.
- **Symptom:** None at runtime.
- **Root cause:** One method opens, parses, classifies, totals, flags and formats text, writing
  into mutable fields that are visible to the whole package. This is the root of the shared-state
  problem in #1, #6 and #7.
- **Why intermittent / load-only / deterministic:** Not applicable.
- **Business risk:** Every change touches the code that has the race conditions.
- **Fix and why this tool:** Split parsing, classification and accumulation, and return an immutable
  result instead of exposing the fields.
- **Evidence:** Read directly from the code at the lines above.

### #14. One class does everything
- **Where:** [whole file](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java). Tier T4.
- **Symptom:** None at runtime.
- **Root cause:** One class is the command line, the domain rules, file reading, threading, the
  data generator and the test harness. Printing is mixed with logic ([L63](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L63), [L88-90](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L88-L90)), and test
  counters sit in production code ([L23-25](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L23-L25), [L93-101](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L93-L101)).
- **Why intermittent / load-only / deterministic:** Not applicable.
- **Business risk:** It is hard to test any part alone.
- **Fix and why this tool:** Separate the domain rules from the edges (printing, files, command line),
  keeping the report output exactly as today.
- **Evidence:** Read directly from the code at the lines above.

### #15. Style violations
- **Where:** wildcard imports [L1-4](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L1-L4); missing braces [L72](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L72); several variables on one line [L119](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L119) and [L154](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L154);
  single-letter names (`r`, `p`, `f`); lines over 100 columns ([L52](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L52), [L58](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L58), [L133](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L133)); banner comments
  [L112](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L112) and [L145](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L145); `throws Exception` on `main`, `tally` and `runOnce`. Tier T4.
- **Symptom:** None at runtime.
- **Root cause:** Written to a lower standard than the team's.
- **Why intermittent / load-only / deterministic:** Not applicable.
- **Business risk:** Slower, riskier reviews.
- **Fix and why this tool:** Fixed as part of the rewrites above, not as a separate change.
- **Evidence:** Read directly from the code at the lines above.

## 3. Most dangerous problem

**A worker can die or a flag can be lost, and nothing tells the clerk.** This is defects
[#1](#1-lost-flags-and-abandoned-files) and [#2](#2-task-failures-and-timeouts-are-invisible),
with [#3](#3-read-errors-are-printed-and-swallowed) and [#4](#4-unknown-consignment-types-are-silently-dropped) close behind.

The purpose of the program is to flag every container over its legal limit before the ship
sails. When it fails loudly (a stack trace, a refusal to run) the clerk knows to check by
hand. When it fails silently, the clerk sees a normal-looking report that is missing
containers:

- A crashed worker abandons the rest of its file, so those containers are never examined.
  The run still prints "N vessels loaded" and a total.
- A lost flag means an overweight container is counted in the total but never listed.
- A one-minute timeout is ignored, so partial results are printed as if complete.
- A missed overweight container means a fine or a refused shipment, which is the cost the
  brief calls "a serious matter".

**Why the others rank lower**

- **Wrong totals and a wrong count ([#6](#6-shared-hashmap-corrupts-totals), [#7](#7-racy-overweight-counter)).**
  These are real errors, but a wrong total does not by itself let an overweight container
  sail. A missing flag does. The business loses money or time when a container is missed, so
  the defects that cause missed containers come first.
- **The leak ([#8](#8-file-handles-leak)).** Nothing goes wrong on a quiet day. It only
  becomes a failure after enough manifests have been opened, at which point new files fail to
  open. That makes #3 worse, because #3 hides those failures. So it is a delayed risk that
  amplifies a silent one, and it ranks below the silent defects themselves.

```mermaid
flowchart TD
    run["tally(threads)<br/>L75-84"] --> pool["pool.execute x 150 files<br/>L77-78"]
    pool --> w["16 workers run processFile()"]
    w --> t["totals<br/>HashMap L19"]
    w --> c["overweightContainers<br/>plain long L20"]
    w --> wl["warnings<br/>ArrayList L21"]
    w -. "exception escapes<br/>nobody told (#2)" .-> lost["rest of file never examined"]
    run --> sum["sum totals, print report<br/>L81-91"]
    t --> sum
    c --> sum
    wl --> sum
    sum --> out["Report looks normal,<br/>but may be incomplete"]
```

## 4. What I observed (check-in)

Environment: 8 logical processors, Java 25 compiled with `--release 21`, starter commit
[`864608e`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/commit/864608e)
([`environment.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/environment.txt)).

| Observation | Group | Evidence |
| --- | --- | --- |
| Wrong grand total, wrong overweight count and wrong flag count, different values every run | **Intermittent** | [E1](#e1-single-normal-run), [E2](#e2-stress-200-runs-on-16-threads) |
| Crashed workers: 8, 7 and 9 in the three batches | **Intermittent** | [E2](#e2-stress-200-runs-on-16-threads) |
| 153 vessels reported when there are 150 files | **Intermittent** | [E1](#e1-single-normal-run) |
| 1 thread: 0 of 100 wrong. 2 threads: 60 of 100. 16 threads: 200 of 200 | **Only under load** | [E3](#e3-control-runs-1-and-2-threads) |
| Readers opened 30000, closed 0, in every batch and even with 1 thread (15000 / 0) | **Deterministic** | [E2](#e2-stress-200-runs-on-16-threads), [E3](#e3-control-runs-1-and-2-threads) |

Reading across the rows:

- **One thread is always right.** The arithmetic and the parsing are correct. The failures
  come from how threads share state, not from the logic.
- **More threads means more failures** (0%, 60%, 100%), because more workers means more
  chances that two touch the same object at the same instant.
- **Only about 4% of runs show a crash, but 100% are wrong.** Most of the damage is silent.
- **The leak does not depend on timing.** [`openLog`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L93-L101)
  is called once per file at [L40](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/src/main/java/BatchTally.java#L40)
  and nothing closes it, so the count is always files times runs.

## 5. Behaviour I will preserve

The brief asks for the program to report exactly what it reports today. The 1-thread run is
the reference, because it is correct (0 of 100 wrong).

- The same output format for `run`: `N vessels loaded, T kg in total.`, then
  `K containers over their legal limit, for example:` and up to five flag lines.
- The same flag text, for example `Overweight: DUA001-01 on VESSEL_001, 28123 kg (domestic limit 28000)`.
- The same limits: more than 28000 kg domestic and more than 26000 kg export, per container.
- The same expected values for the sample data: 191,802,923 kg and 251 overweight containers ([`EXPECTED.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/864608e/data/EXPECTED.txt)).

One intended difference to record: the "for example" lines currently show whichever five flags
were added first, so their order changes between runs. That order is not stable today and is not
part of the contract.

## 6. Evidence

Each block is the output of the original, unmodified code, committed in
[`8ad0d64`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/commit/8ad0d64).

### E1 Single normal run
[`evidence/before-run.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-run.txt) (8 threads):

| | Reported | Correct |
| --- | --- | --- |
| Vessels | 153 | 150 |
| Total weight (kg) | 182,515,346 | 191,802,923 |
| Overweight containers | 238 | 251 |

More vessels than files is only possible if the map was corrupted. See [#6](#6-shared-hashmap-corrupts-totals).

### E2 Stress, 200 runs on 16 threads
[`before-1.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-1.txt),
[`before-2.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-2.txt) and
[`before-3.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/before-3.txt):

| Batch | Wrong | With a crashed worker | Readers opened / closed | Seconds |
| --- | --- | --- | --- | --- |
| 1 | 200 of 200 | 8 | 30000 / 0 | 2.56 |
| 2 | 200 of 200 | 7 | 30000 / 0 | 2.82 |
| 3 | 200 of 200 | 9 | 30000 / 0 | 2.84 |

Every run is wrong, but only about 4% show a crash, so most of the damage is silent. The
crash count changes between batches, which is what intermittent looks like.

### E3 Control runs, 1 and 2 threads
[`control-1thread.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/control-1thread.txt) and
[`control-2threads.txt`](https://github.com/isaiah-lartey/Java-Advanced-Lab-1/blob/8ad0d64/evidence/control-2threads.txt):

| Threads | Wrong | Crashed | Readers opened / closed |
| --- | --- | --- | --- |
| 1 | 0 of 100 | 0 | 15000 / 0 |
| 2 | 60 of 100 | 2 | not recorded here |
| 16 | 200 of 200 | 7 to 9 per batch | 30000 / 0 |

The 1-thread row is correct and still leaks, so the logic is sound and the leak is independent
of threads.