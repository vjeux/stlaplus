---- MODULE EarlySortedInTheMiddle ----
\* C has its value when E begins, as it was written. E asks D, then it sorts C, and then it asks D again: no other definition gets a value in between.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
RECURSIVE A
Sum(x, y) == 10 * y + x
C == UNION {{3, 0}, 1..2}
D(k) == FoldSet(Sum, 0, C) + k * Cardinality({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
E == <<D(1), D(1), {D(j) : i \in 1..900, j \in 1..2}, C = 0..3, D(1), D(1), {D(j) : i \in 1..900, j \in 1..2}>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, E, D(1)>>
        /\ PrintT(out')
====
