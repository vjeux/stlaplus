---- MODULE HiddenInFilterListed ----
(* The same with the list first: TLC does not fail, and here PrintT, which leaves state 39 to TLC, found q without a list. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
N == {y \in U : Cardinality(y) > 7}
T == LET q == {y \in U : Cardinality(y) > 7} IN {x \in U : IF x = {1} THEN q = {} ELSE ("a" \in q) \/ TRUE}
Init == n = 0 /\ o = 0
A == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => {1} \in T)
B == n = 39 /\ n' = n + 1 /\ o' = ({2} \in T) /\ PrintT("look")
Next == A \/ B
====
