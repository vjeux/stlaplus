---- MODULE KeptInRecord ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = [i \in 1..2 |-> 0]
Next == n < 60 /\ n' = n + 1 /\ x' = [a |-> [i \in 1..2 |-> i * n]].a
Inv == n < 50 \/ IsFiniteSet(x)
====
