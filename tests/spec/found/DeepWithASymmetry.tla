---- MODULE DeepWithASymmetry ----
\* or: Error: TLC threw an unexpected exception.
\* or: Error: when writing the disk (StatePoolWriter.run):
\* long states
\* many states
\* More than 32,767 levels, and in the last ones more states than TLC's queue has on a page. TLC can't write states of such a level to its disk, and says so. When several workers searched in the order of one, a phase went on beyond that level, and
\* the run ended without an error. The many first states make the table so large that it doesn't have to grow on the way: that ends a phase, too.
\* compiler: -Dstla.compile.crew=8 -Dstla.compile.crew.while=0 -Dstla.compile.crew.least=1
EXTENDS Integers, TLC
CONSTANTS a, b
VARIABLES n, k, o
Init == n \in {0, 40000} /\ k \in (IF n = 0 THEN {0} ELSE 1..300000) /\ o = a
Long == n < 32760 /\ n' = n + 1 /\ UNCHANGED <<k, o>>
Wide == n = 32760 /\ n' = n + 1 /\ k' \in 1..9000 /\ o' \in {a, b}
On == n > 32760 /\ n < 32770 /\ n' = n + 1 /\ UNCHANGED <<k, o>>
Next == Long \/ Wide \/ On
Sym == Permutations({a, b})
====
