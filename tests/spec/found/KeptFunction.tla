---- MODULE KeptFunction ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = [i \in 1..2 |-> 0]
A(g) == g[1] = n /\ x' = g
Next == n < 60 /\ n' = n + 1 /\ A([i \in 1..2 |-> i * n])
Inv == n < 50 \/ IsFiniteSet(x)
====
