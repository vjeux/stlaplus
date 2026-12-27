---- MODULE HiddenInFilter ----
(* The filter T keeps q for its condition. {1} \in T makes TLC list q, and it is empty. {2} \in T compares a string with what q may have, and fails as long as there is no list: so TLC fails in state 39, and here an error was missing. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
N == {y \in U : Cardinality(y) > 7}
T == LET q == {y \in U : Cardinality(y) > 7} IN {x \in U : IF x = {1} THEN q = {} ELSE ("a" \in q) \/ TRUE}
Init == n = 0 /\ o = 0
A == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 49 => {1} \in T)
B == n = 39 /\ n' = n + 1 /\ o' = ({2} \in T)
Next == A \/ B
====
