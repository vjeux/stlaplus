---- MODULE TwoViolations ----
\* One of four next states of the first state violates First, and Later does not hold one step further.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 9 /\ n' = n + 1 /\ (IF n = 0 THEN k' \in 1..4 ELSE k' = k)
First == ~(n = 1 /\ k = 4)
Later == n < 2
====
