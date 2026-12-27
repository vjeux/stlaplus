---- MODULE ComparedInFilter ----
(* R is only compared in the condition of the filter, and TLC works that out in state 25, when it looks for 1 in K. K has no Seq(S) in it. *)
EXTENDS Integers, Sequences
VARIABLES n, o
R == Seq({3, 1, 2})
K == {x \in Nat : R = R}
Init == n = 0 /\ o = TRUE
Next == n < 60 /\ n' = n + 1 /\ o' = (IF n = 49 THEN <<"zz">> \in R ELSE IF n = 25 THEN 1 \in K ELSE <<3>> \in R)
====
