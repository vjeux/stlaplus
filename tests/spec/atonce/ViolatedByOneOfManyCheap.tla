---- MODULE ViolatedByOneOfManyCheap ----
\* The same, and the others are cheap.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 40 /\ n' = n + 1 /\ IF n = 0 THEN k' \in 1..1024 ELSE k' = k
Inv == ~(n = 1 /\ k = 1024)
====
