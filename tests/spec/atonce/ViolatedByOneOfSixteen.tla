---- MODULE ViolatedByOneOfSixteen ----
\* The same with sixteen next states.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 40 /\ n' = n + 1 /\ k' \in {j \in 1..16 : n = 0 \/ j = k}
Inv == ~(n = 1 /\ k = 16)
====
