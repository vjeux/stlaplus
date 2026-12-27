---- MODULE UnionInOrder ----
(* A member of a UNION: TLC asks one set after the other. As written the set with the strings comes first, with a list {1} does, and that fails. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == {{"a", "b", "c"}} \cup ((SUBSET {1, 2}) \ (SUBSET {2}))
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => Cardinality(R) > 1)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' = ((IF n > 3 THEN "a" ELSE "b") \in UNION R) ELSE o' = 0
Next == A \/ B
====
