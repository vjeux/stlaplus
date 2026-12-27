---- MODULE HiddenInExcept ----
(* What an EXCEPT puts into a function without a list of its values stands beside the function. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
T == [[x \in U |-> {}] EXCEPT ![{1}] = {y \in U : Cardinality(y) > 7}]
Init == n = 0 /\ o = 0
A == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 49 => T[{1}] = {})
B == n = 39 /\ n' = n + 1 /\ o' = ("a" \in T[{1}])
Next == A \/ B
====
