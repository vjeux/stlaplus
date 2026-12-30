---- MODULE TwoViolationsWide ----
\* The same with more next states.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 9 /\ n' = n + 1 /\ (IF n = 0 THEN k' \in 1..8 ELSE k' = k)
First == ~(n = 1 /\ k = 8)
Later == n < 3
====
