---- MODULE P8 ----
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, v0
Init == n = 0 /\ v0 = {0}
Next == n < 694 /\ n' = n + 1 /\ v0' = {i * 3 : i \in 0..17999} \cup {n}
Inv == n >= 0
====
