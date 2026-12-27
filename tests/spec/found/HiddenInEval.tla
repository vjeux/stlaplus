---- MODULE HiddenInEval ----
(* TLC keeps the value of TLCEval at its place in the text. The set inside of it gets a list in state 7, and then 5 is not in it. Before that TLC compares 5 with sets, and fails: so did this in state 9. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, o
P == IF n < 0 THEN <<>> ELSE TLCEval(<<{x \in UNION {SUBSET {1, 2}, SUBSET {2, 3}} : Cardinality(x) > 7}>>)
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 7 => Cardinality(P[1]) = 0)
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ o' = (5 \in P[1])
Next == A \/ B
====
