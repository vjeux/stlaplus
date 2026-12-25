---- MODULE P0 ----
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, v0
Init == n = 0 /\ v0 = [i \in 1..5032 |-> <<i, {}>>]
Next == n < 4968 /\ n' = n + 1 /\ v0' = [v0 EXCEPT ![1 + (n % 5032)] = <<n, {n}>>]
Inv == n >= 0
====
