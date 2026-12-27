---- MODULE ListedNone ----
(* Nothing passes the filter. With a list, 5 \in R is FALSE. Before, TLC compares 5 with the members of the union, and fails. Here TLC had no list, though it has listed R in state 25. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == {x \in (SUBSET {1, 2}) \cup (SUBSET {2, 3}) : Cardinality(x) > 7}
P == <<R, 1>>
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => Cardinality(P[1]) = 0)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' = (5 \in R) ELSE o' = 0
Next == A \/ B
====
