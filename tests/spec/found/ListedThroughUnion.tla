---- MODULE ListedThroughUnion ----
(* t is empty, so TLC gives back its own object of R for t \cup R, and to count its members lists that. The code counted bits. *)
EXTENDS Integers, FiniteSets
VARIABLES n, o, t
R == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
Init == n = 0 /\ o = 0 /\ t = {}
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ t' = {} /\ o' = 0 /\ (n = 25 => Cardinality(t \cup R) > 1)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ t' = {} /\ IF n > 30 THEN o' \in R ELSE o' = 0
Next == A \/ B
====
