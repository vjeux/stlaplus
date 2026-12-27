---- MODULE HiddenByOperator ----
(* The condition of the filter calls P, and P has q in its context. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
N == {y \in U : Cardinality(y) > 7}
F(S, P(_)) == {x \in S : P(x)}
T == LET q == {y \in U : Cardinality(y) > 7}
         B0(x) == IF x = {1} THEN q = {} ELSE ("a" \in q) \/ TRUE
     IN F(U, B0)
Init == n = 0 /\ o = 0
A == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 49 => {1} \in T)
B == n = 39 /\ n' = n + 1 /\ o' = ({2} \in T)
Next == A \/ B
====
