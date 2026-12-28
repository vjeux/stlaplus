---- MODULE SubsetOfUnion ----
\* As SubsetOfFilter: the triple can be compared with all pairs, because they are shorter. In the second part of the union, TLC compares {3} with 4 and fails.
EXTENDS Integers
VARIABLES n, r
Init == n = 0 /\ r = FALSE
Next == n < 9 /\ n' = n + 1 /\ r' = IF n < 6 THEN n \in 1..3 ELSE {y \in {4} \X {4} \X {{3}} : n > 3} \subseteq ({y \in {4} \X {4} : y[2] > n} \cup {y \in {4} \X {4} \X {4} : y[2] > n})
====
