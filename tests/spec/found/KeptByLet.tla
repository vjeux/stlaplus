---- MODULE KeptByLet ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = [i \in 1..2 |-> 0]
Next == n < 60 /\ n' = n + 1 /\ x' = LET f == [i \in 1..2 |-> i * n] IN IF f[1] > 40 THEN f ELSE x
Inv == n < 50 \/ ~x
====
