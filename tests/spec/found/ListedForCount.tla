---- MODULE ListedForCount ----
(* Cardinality lists TLC's own F, and from then on it compares 1 with the members of F instead of asking SUBSET. A loop in the filter has code of its own, which asks the evaluator while that is at work on F: the evaluator must
   not forget meanwhile that F was listed. *)
EXTENDS Integers, FiniteSets
VARIABLES n, x, y
F == {q \in SUBSET (SUBSET [1..1 -> {"ab", "b", ""}]) : Cardinality(q) = 2}
Init == n = 0 /\ x \in F /\ y \in 0..1
Next == n < 1 /\ n' = n + 1 /\ x' = (IF x \in F THEN 1 ELSE 2) /\ y' = Cardinality(F)
Inv == x \in F \/ TRUE
====
