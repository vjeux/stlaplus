---- MODULE SharedOrder ----
(* A_a has a type, so TLC can't compare it with a number. Sorted, it comes last, and the search ends before it. As it was written it comes first. The first condition sorts the set, but only with b = 1. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS A_a, m1
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Inv == LET s == {A_a, m1, 2} IN (b = 1 => Cardinality(s) > 1) /\ (a = 2 => 1 \notin s)
====
