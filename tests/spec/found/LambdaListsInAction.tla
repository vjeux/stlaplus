---- MODULE LambdaListsInAction ----
(* The same with a constant that P lists: TLC's own object gets the list. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
N == {y \in U : Cardinality(y) > 7}
Init == n = 0 /\ o = 0
A(P(_)) == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 49 => P({}))
B(P(_)) == n = 39 /\ n' = n + 1 /\ o' = P({"a"})
Next == A(LAMBDA x : IF x = {} THEN N = {} ELSE ("a" \in N) \/ TRUE) \/ B(LAMBDA x : IF x = {} THEN N = {} ELSE ("a" \in N) \/ TRUE)
====
