# Compiled definitions: measured, and not built

Large specifications, such as programs that were translated from TypeScript, spend most of their time in TLC's evaluator, because they are too large for the compiler. This is what machine code for whole definitions would bring there. It was measured in December 2026, so that nobody has to do it twice. At that time this program had an evaluator of its own for definitions, `Quick`, with a frame for the names instead of TLC's chain; it is gone, and TLC's own does the work.

## What was measured

The definitions that a run needs were written out as Java code, one function for each large part, with the frames of `Quick` and in the same order, and built into the program. (`Quick` was a second evaluator for the bodies of definitions, with a small array for the names instead of TLC's chain. Version 1.45.0 has only TLC's own one any more, and that is faster.) So the code was there from the start, and Clang had optimized it. Machine code that the program makes itself is not likely to be better, but that was not tried. The output was the same as before, but for the estimate that depends on fingerprints. Two specifications, one with 183,062 generated states and one with 13,411; one worker, seconds of the whole run, each number is one run on the same machine:

| | 183,062 states | 13,411 states |
|---|---|---|
| As it is | 42.0, 42.2 | 111.3 |
| Code, arguments put off as in `Quick` | 40.5, 40.3 (as it is, in that program: 42.2) | not measured |
| Code, arguments worked out at once where nobody can notice it | 34.1, 35.7 | 91.6, 94.4 |
| Code, arguments worked out at once wherever they are asked for in any case | 30.7, 30.7 | 85.2 |
| No code, `Quick` works out the arguments at once wherever they are asked for in any case | 38.8, 40.2, 39.9 (as it is: 41.0, 43.2, 42.7) | 106.1, 106.3, 113.9 (as it is: 108.0, 113.1, 115.5) |

- **Neither of the two brings much alone.** Code only takes away the walk through the tree, and a value that is worked out at once only brings something if it can stay in a register.
- **The third row is the one that counts.** An argument may only be worked out before TLC would do it if nobody can notice: nothing prints, fails or sorts something in between. That leaves out about a quarter of the places. The number is still a little too good, because the test did not look at comparisons that sort a set.
- **The limit:** in the best case, 13.8 of 33.6 seconds were in the code and in what was left of `Quick`. The rest are the values, the collector and other parts of TLC. So even code that takes no time at all would only halve this run.

## What it would need

- **A generator for references.** The one that is there (`Code`, `Mach`) only knows numbers. Each value would also have to be written to the stack of references, because the collector looks for it there. Objects never move, so a register stays valid.
- **Calls back into the program.** Blood can export functions with the calling convention of C, but without exceptions. So an error would have to come back as a sign.
- **A build for each attempt.** Such code depends on how objects lie in memory, so it could not be tried inside of Java's TLC, as everything else in `spec/` can.

Improvements of `Quick` itself brought the first specification from 41 to 33 seconds in the same night, without any of that.
