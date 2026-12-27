---- MODULE ListedText ----
(* The filter has members, so TLC fails in both ways, but with another text: with a list it compares 5 with a member. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == {x \in (SUBSET {1, 2}) \cup (SUBSET {2, 3}) : Cardinality(x) < 2}
P == <<R, 1>>
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => Cardinality(P[1]) > 1)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' = (5 \in R) ELSE o' = 0
Next == A \/ B
====
