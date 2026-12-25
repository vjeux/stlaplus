---- MODULE Big ----
EXTENDS Naturals
VARIABLES n, f
Init == n = 0 /\ f = [i \in 0..20000 |-> i]
Next == n < 9000 /\ n' = n + 1 /\ f' = [i \in 0..20000 |-> i]
====
