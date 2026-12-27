---- MODULE ComparedSequences ----
(* Here TLC compares R in state 25, and that sorts the S. From then on TLC looks for "zz" in another way. The S has no name, so nobody can compare it with that of TLC's object. *)
EXTENDS Integers, Sequences
VARIABLES n, o
R == Seq({3, 1, 2})
Init == n = 0 /\ o = TRUE
Next == n < 60 /\ n' = n + 1 /\ o' = (IF n = 49 THEN <<"zz">> \in R ELSE IF n = 25 THEN R = R ELSE <<3>> \in R)
====
