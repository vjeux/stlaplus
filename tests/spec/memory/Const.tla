---- MODULE Const ----
EXTENDS Naturals
VARIABLES n, f
Init == n = 0 /\ f = [i \in 0..2000 |-> i]
Next == n < 6000 /\ n' = n + 1 /\ f' = [i \in 0..2000 |-> i]
====
