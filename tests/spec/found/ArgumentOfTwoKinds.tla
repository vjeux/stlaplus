---- MODULE ArgumentOfTwoKinds ----
(* The argument is a set that nobody can sort. Nobody has to, so that is no error. *)
EXTENDS Integers, TLC
VARIABLES n, p
Init == n = 0 /\ p = 0
Act(q) == n < 60 /\ n' = n + 1 /\ p' = IF n > 70 THEN q ELSE n % 3
Next == \E r \in {{1, "a"}} : Act(r)
====
