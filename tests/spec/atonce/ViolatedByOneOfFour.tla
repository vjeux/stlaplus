---- MODULE ViolatedByOneOfFour ----
\* The first state has four next states, and the last one violates Inv.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 40 /\ n' = n + 1 /\ k' \in {j \in 1..4 : n = 0 \/ j = k}
Inv == ~(n = 1 /\ k = 4)
====
