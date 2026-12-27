---- MODULE LambdaInAction ----
(* TLC keeps P in the context of the actions, with an evaluator that prints. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
U == (SUBSET (1..2)) \cup (SUBSET (2..3))
Init == n = 0 /\ o = 0
A(P(_)) == n < 60 /\ n # 39 /\ n' = n + 1 /\ o' = 0 /\ (n = 49 => P(1))
B(P(_)) == n = 39 /\ n' = n + 1 /\ o' = P(2)
Next == A(LAMBDA x : PrintT(<<"P", x>>)) \/ B(LAMBDA x : PrintT(<<"P", x>>))
====
