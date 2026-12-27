---- MODULE SubsetInOrder ----
(* `\subseteq` ends at the first member of R that is not in the other set. As written that is <<5>>, with a list <<3>> comes first and fails. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == [{1} -> {5}] \cup [{1} -> {3}]
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => Cardinality(R) > 1)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' = (R \subseteq {x \in R : IF x[1] = 5 THEN FALSE ELSE x[2] = n}) ELSE o' = 0
Next == A \/ B
====
