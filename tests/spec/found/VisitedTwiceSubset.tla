---- MODULE VisitedTwiceSubset ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, e
Init == n = 0 /\ e = 0
Next == n < 9 /\ n' = n + 1 /\ \E S \in SUBSET {1, 2} : e' \in (S \cup (UNION 1..0)) \cup {1}
====
