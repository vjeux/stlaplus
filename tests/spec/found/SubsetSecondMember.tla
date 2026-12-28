---- MODULE SubsetSecondMember ----
\* As SubsetOfFilter: <<4>> can be compared with all pairs, because it is shorter. <<4, {3}>> can't. TLC looks for that one first, as it is written, but in order it is the second one.
EXTENDS Integers
VARIABLES n, r
Init == n = 0 /\ r = FALSE
Next == n < 9 /\ n' = n + 1 /\ r' = IF n < 6 THEN n \in 1..3 ELSE {y \in ({4} \X {{3}}) \cup [{1} -> {4}] : n > 3} \subseteq {y \in {4, 5} \X {4} : y[2] > n}
====
