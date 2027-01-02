---- MODULE EarlyUntilItHasAValue ----
\* C prints. Without a value, each D prints, and from then on none of them.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE A
C == IF PrintT("C is worked out") THEN 1 ELSE 2
D(k) == C + Cardinality({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..200, j \in 1..2}, D(1), D(1), D(2)>>
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, D(1)>>
        /\ PrintT(out')
====
