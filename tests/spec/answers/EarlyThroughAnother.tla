---- MODULE EarlyThroughAnother ----
\* D comes to C through two others.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
RECURSIVE A
Sum(x, y) == 10 * y + x
C == UNION {{3, 0}, 1..2}
G(k) == FoldSet(Sum, 0, C) + k
H(k) == IF k > 0 /\ k < 9 THEN G(k) + Cardinality({i \in 1..5 : i # k}) ELSE 0
D(k) == IF k > 0 /\ k < 9 THEN H(k) + Cardinality({i \in 1..5 : i < k}) ELSE 0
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
