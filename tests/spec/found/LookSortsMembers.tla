---- MODULE LookSortsMembers ----
(* To look for a record in S, TLC compares it with the members of S, and sorts these. The error in state 49 shows one of them. *)
EXTENDS Integers, Sequences
Order == [a |-> 0, b |-> 0]
VARIABLES n, o
R == Seq({[b |-> 1, a |-> 2], [b |-> 0, a |-> 2]})
Init == n = 0 /\ o = TRUE
Next == n < 60 /\ n' = n + 1 /\ o' = IF n = 49 THEN <<"zz">> \in R ELSE n # 25 \/ <<[b |-> 5, a |-> 2]>> \notin R
====
