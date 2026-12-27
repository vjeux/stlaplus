---- MODULE HiddenInFunction ----
(* A function without a list of its values keeps the argument q. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
N == {y \in U : Cardinality(y) > 7}
G(q) == [x \in U |-> IF x = {1} THEN q = {} ELSE ("a" \in q) \/ TRUE]
T == G({y \in U : Cardinality(y) > 7})
Init == n = 0 /\ o = 0
A == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 49 => T[{1}])
B == n = 39 /\ n' = n + 1 /\ o' = T[{2}]
Next == A \/ B
====
