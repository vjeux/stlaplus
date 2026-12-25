---- MODULE VisitedTwiceLater ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, e
Init == n = 0 /\ e = 0
Next == n < 9 /\ n' = n + 1 /\ e' \in ({1} \cup UNION {{n}, n..n}) \cup {1}
====
