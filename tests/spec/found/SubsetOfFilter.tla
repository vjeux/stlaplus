---- MODULE SubsetOfFilter ----
\* TLC asks a filter for each member of the first set, and that looks into its own set before it knows whether the condition holds: {4} is no pair, and TLC says so.
EXTENDS Integers
VARIABLES n, r
Init == n = 0 /\ r = FALSE
Next == n < 9 /\ n' = n + 1 /\ r' = IF n < 6 THEN n \in 1..3 ELSE {y \in SUBSET {4} : n \in y \/ n > 3} \subseteq {y \in {5} \X {5} : y[1] > n}
====
