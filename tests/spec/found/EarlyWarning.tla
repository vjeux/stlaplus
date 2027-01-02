---- MODULE EarlyWarning ----
\* Each D warns of a place that isn't there.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == [[a |-> k] EXCEPT !.b = Cardinality({i \in 1..5 : i # k})]
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, D(1)>>
        /\ PrintT(out')
====
