---- MODULE EarlyBeforeItStaysAsWritten ----
\* As soon as C has its value, TLC keeps it as it was written, and whoever sorts it changes it for all others. Before that, each one has a C of its own. So D has answers before C has its value, and none afterwards.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
RECURSIVE A
Sum(x, y) == 10 * y + x
C == UNION {{3, 0}, 1..2}
D(k) == FoldSet(Sum, 0, C) + k * Cardinality({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
E == Cardinality(C) + (IF C = 0..3 THEN 1 ELSE 0)
F == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, E, F, D(1)>>
        /\ PrintT(out')
====
