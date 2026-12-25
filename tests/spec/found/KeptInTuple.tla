---- MODULE KeptInTuple ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = [i \in 1..2 |-> 0]
Next == n < 60 /\ n' = n + 1 /\ x' = <<[i \in 1..2 |-> i * n], [i \in 1..2 |-> n]>>[1 + (n % 2)]
Inv == n < 50 \/ IsFiniteSet(x)
====
