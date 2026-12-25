---- MODULE NeverReached ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = 0
Next == n < 60 /\ n' = n + 1 /\ x' = 0 /\ (n < 1000 \/ {z \in (-2)..2147483647 : TRUE} = {}) /\ (n < 1000 \/ \E z \in 1..2147483647 : z = n)
Inv == n < 1000 \/ {z \in (0 - 2147483647)..2147483647 : z = n} = {}
====
