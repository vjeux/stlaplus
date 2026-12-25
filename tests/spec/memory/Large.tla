---- MODULE Large ----
EXTENDS Naturals
VARIABLES n, f
Init == n = 0 /\ f = [i \in 0..2000 |-> i]
Next == n < 6000 /\ n' = n + 1 /\ f' = [f EXCEPT ![n % 2001] = @ + 1, ![(n * 7) % 2001] = 5]
====
