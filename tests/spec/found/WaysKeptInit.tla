---- MODULE WaysKeptInit ----
(* As WaysOfAKeptOne, for initial states. *)
EXTENDS Integers
VARIABLES n, a, b
G(p) == (p => TRUE) /\ p
Init == a = TRUE /\ b = TRUE /\ G(a \/ b) /\ n \in 1..3000
Next == n < 0 /\ UNCHANGED <<n, a, b>>
====
