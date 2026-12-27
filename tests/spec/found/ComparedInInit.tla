---- MODULE ComparedInInit ----
(* The same in the initial states. *)
EXTENDS Integers, Sequences
VARIABLES n, o
R == Seq({3, 1, 2})
Init == n = 0 /\ o = TRUE /\ R = R
Next == n < 60 /\ n' = n + 1 /\ o' = ((IF n = 49 THEN <<"zz">> ELSE <<3>>) \in R)
====
