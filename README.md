# Dua Timber Exporters: Daily Manifest Tally

Starter repository for the **Java Advanced** applied lab. Read the lab brief
alongside this repository; it explains the business, what you must deliver, and how
your work is assessed.

## What this is

This is the tally that reads the port's manifests, one per vessel, totals the weight loaded on each vessel and flags every container over its legal limit. It passes casual use, but under load it is unreliable: the totals are
sometimes wrong, now and then it crashes, and it leaks resources the longer it runs.
Your job is to work out why, fix it properly, and prove it is fixed, without changing
what it reports.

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

## What to hand in

See the lab brief: DIAGNOSIS.md, committed before your first code change and using the
stress results as evidence; a corrected version that is right under load, with before and
after stress results; a short design rationale; and one improvement. You will talk
through your work in a live review.
