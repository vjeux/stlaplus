---- MODULE WaysNotKept ----
(* A name of a LET is not kept in an action: TLC goes through its expression each time. *)
EXTENDS Integers
VARIABLES n, a, b
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 2000 /\ (LET p == a \/ b IN p => p) /\ n' = n + 1 /\ UNCHANGED <<a, b>>
====
