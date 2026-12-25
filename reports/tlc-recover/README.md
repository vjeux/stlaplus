# After recovery from a checkpoint, TLC can report a property as violated that holds

`Holds` in `E.tla` is true for every behavior: `([]<>leaf) => ([]<>(leaf \/ x = N))`.
A run from the start says so. A run that is recovered from `checkpoint` reports a violation, with a complete counterexample.

## Reproduce

Put `tla2tools.jar` and `CommunityModules.jar` into this directory (`E.tla` uses `IOUtils`), then:

```
cp -r checkpoint run && java -cp tla2tools.jar:CommunityModules.jar tlc2.TLC -workers 8 -fp 1 -seed 1 -recover run E
```

Seen with TLC2 Version 2026.12.24.201134 (rev: cc8aa01) and 2026.12.16.022133 (rev: 7c00e6c), Java 21, Linux: in 12 of 12 runs each. The checkpoint is from the older one.

- Expected: `Model checking completed. No error has been found.` (exit code 0)
- Actual: `Error: Temporal properties were violated.`, 225 states, `State 226: Stuttering` (exit code 13)

Without `-recover run` the same command gives the expected result.

## Why

The disk graph for liveness checking has two files, `nodes_0` and `ptrs_0`. A checkpoint stores how long they are.
When TLC is killed later, the files on disk are longer than that: they also contain records of work that is lost.

`AbstractDiskGraph.recover()` goes back to the stored positions, but it leaves the rest of the files in place.
`makeNodePtrTbl()`, which every liveness check calls first, reads `ptrs_0` up to `length()`, not up to the current position.
So until the recovered run has written as much as the lost one, a check also reads old records.

An old record points to a place in `nodes_0` where the recovered run has written another state by now.
Mostly the check then fails with an `EOFException`, or later with a `RuntimeException` without a message.
But if the place happens to be the beginning of another record, TLC takes that record for the state's own.
When the state is explored again, its transitions are added to that record, and the result is written back.
In this example a state with `leaf = FALSE` gets the result of the check for `leaf` from a state with `leaf = TRUE`.

## Change

`recover.diff` cuts both files at the stored positions. With it, the command above gives the expected result, in 12 of 12 runs with cc8aa01.
The file in the repository has Windows line endings, and so has the diff; `git apply` takes it as it is.

## Without the change

`-lncheck final` avoids it here: then the only liveness check comes when all lost states have been explored again.

## How the checkpoint was made

By TLC, killed with SIGKILL; no file was changed afterwards.

```
env -i PATH=/usr/bin:/bin FIRST=1 java -Dtlc2.TLCGlobals.chkpt=1 -Dtlc2.TLC.progressInterval=3 -cp ... tlc2.TLC -workers 8 -fp 1 -seed 1 -noTE E
```

It was killed as soon as `ptrs_0` had 8192 bytes (512 records), seven records after its last checkpoint.
`Work` in `E.tla` is always `TRUE`. It only takes time (`sleep`), so that the workers finish in an order that shows the error every time.
With a similar specification that only computes, without any chosen times, it came up once in 1,467 recoveries of 60 killed runs; 783 of them failed with an exception.
