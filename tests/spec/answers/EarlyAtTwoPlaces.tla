---- MODULE EarlyAtTwoPlaces ----
\* The same with two calls, and the second one is the one that matters.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
RECURSIVE A
Sum(x, y) == 10 * y + x
C == UNION {{3, 0}, 1..2}
G(k) == <<k, {i \in 1..5 : i # k}>>
D(k) == FoldSet(Sum, 0, C) + k * Cardinality({i \in 1..5 : i # k})
Ask(m) == <<{G(j) : i \in 1..900, j \in 1..2}, {D(j) : i \in 1..900, j \in 1..2}>>
A == Ask(1)
E == <<Ask(1), C = 0..3, Ask(1)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, E>>
        /\ PrintT(out')
====
