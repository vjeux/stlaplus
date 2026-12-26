---- MODULE WaysKeptNext ----
(* As WaysOfAKeptOne, behind the first value of the next state. *)
EXTENDS Integers
VARIABLES n, a, b
G(p) == n' = n + 1 /\ (p => TRUE) /\ p
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 2000 /\ G(a \/ b) /\ UNCHANGED <<a, b>>
====
