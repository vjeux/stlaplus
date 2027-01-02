---- MODULE EarlyThatPrints ----
\* D prints each time, also while the constants get their values.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF PrintT(<<"says", k>>) THEN k ELSE 0
D(k) == Says(k) + Cardinality({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..200, j \in 1..2}, D(1), D(1), D(2)>>
B == <<D(1), A, D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, D(1)>>
        /\ PrintT(out')
====
