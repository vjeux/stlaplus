---- MODULE EarlyAtTheSamePlace ----
\* Ask has the only call of D. A comes through there before C has its value, and nothing in D can change then. E comes through there afterwards, and sorts C in the middle: so the very same call may not keep anything any more.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
RECURSIVE A
Sum(x, y) == 10 * y + x
C == UNION {{3, 0}, 1..2}
D(k) == FoldSet(Sum, 0, C) + k * Cardinality({i \in 1..5 : i # k})
Ask(m) == {D(j) : i \in 1..900, j \in 1..2}
A == Ask(1)
E == <<Ask(1), C = 0..3, Ask(1)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, E>>
        /\ PrintT(out')
====
