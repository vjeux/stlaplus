---- MODULE ListedInContext ----
(* Q stands in the context of the action, with TLC's own object of R. The register counts the next states, so there were other states here, too, not only more of them. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o, c
R == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
Init == TLCSet(1, 0) /\ c = 0 /\ n = 0 /\ o = 0
A(Q) == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ c' = c /\ (n = 25 => Cardinality(Q) > 1)
B(Q) == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ IF n > 30 THEN o' \in Q /\ TLCSet(1, TLCGet(1) + 1) /\ c' = TLCGet(1) ELSE o' = 0 /\ c' = c
Next == \E Q \in {R} : A(Q) \/ B(Q)
====
