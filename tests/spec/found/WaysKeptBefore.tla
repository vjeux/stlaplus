---- MODULE WaysKeptBefore ----
(* As WaysOfAKeptOne: here the value comes from what TLC has done behind this place, for the first part of the disjunction. *)
EXTENDS Integers
VARIABLES n, a, b
G(p) == (TRUE \/ p) /\ (p => TRUE)
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 2000 /\ G(a \/ b) /\ n' = n + 1 /\ UNCHANGED <<a, b>>
====
