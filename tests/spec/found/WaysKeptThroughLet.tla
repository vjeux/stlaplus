---- MODULE WaysKeptThroughLet ----
(* As WaysOfAKeptOne: somebody asks for the value of the argument by way of another name. *)
EXTENDS Integers
VARIABLES n, a, b
G(p) == (LET q == p IN q => q) /\ p
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 2000 /\ G(a \/ b) /\ n' = n + 1 /\ UNCHANGED <<a, b>>
====
