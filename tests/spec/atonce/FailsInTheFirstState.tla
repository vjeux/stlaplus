---- MODULE FailsInTheFirstState ----
\* The first state can't get a next one: the type of a number is wrong.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k \in 1..3
Next == n < 40 /\ n' = n + (IF n = 0 /\ k = 2 THEN "one" ELSE 1) /\ k' = k
====
