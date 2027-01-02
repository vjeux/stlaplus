---- MODULE EarlyInPlaceOfAnOperator ----
\* The configuration puts Op in place of an operator.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
CONSTANT C(_)
RECURSIVE A
Sum(x, y) == 10 * y + x
K == UNION {{3, 0}, 1..2}
Op(k) == FoldSet(Sum, k, K)
D(k) == C(k) + k * Cardinality({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
E == Cardinality(K) + (IF K = 0..3 THEN 1 ELSE 0)
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, E, D(1), C(1)>>
        /\ PrintT(out')
====
