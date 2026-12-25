---- MODULE SharedFunction ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
First == [a |-> 0, b |-> 0]
A(g) == \/ n < 30 /\ n' = n + 1 /\ x' = g
        \/ n < 30 /\ g[1] = n /\ PrintT(n) /\ n' = n + 1 /\ x' = g
Init == n = 0 /\ x = [i \in 1..2 |-> 0]
Next == A([i \in 1..2 |-> i * n])
Inv == n < 25 \/ IsFiniteSet(x)
====
