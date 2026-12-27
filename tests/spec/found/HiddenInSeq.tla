---- MODULE HiddenInSeq ----
(* Seq(S) keeps S to itself. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
T == Seq({y \in U : Cardinality(y) > 7})
Init == n = 0 /\ o = 0
A == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => T = Seq({}))
B == n = 39 /\ n' = n + 1 /\ o' = (<<"a">> \in T)
Next == A \/ B
====
