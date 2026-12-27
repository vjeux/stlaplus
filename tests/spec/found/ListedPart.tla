---- MODULE ListedPart ----
(* TLC keeps R as it was written until somebody compares it: then {} and {2} come only once. Here that somebody has R as a part of another constant. So the number of next states changes in state 25. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
P == <<R, 1>>
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => Cardinality(P[1]) > 1)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' \in R ELSE o' = 0
Next == A \/ B
====
