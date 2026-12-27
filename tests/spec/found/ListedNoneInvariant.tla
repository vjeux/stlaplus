---- MODULE ListedNoneInvariant ----
(* The same in an invariant. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
R == {x \in (SUBSET {1, 2}) \cup (SUBSET {2, 3}) : Cardinality(x) > 7}
P == <<R, 1>>
Inv == o # 1 \/ 5 \notin R
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => Cardinality(P[1]) = 0)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' = 1 ELSE o' = 0
Next == A \/ B
====
