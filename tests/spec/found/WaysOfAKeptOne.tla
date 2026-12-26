---- MODULE WaysOfAKeptOne ----
(* TLC keeps the value of an argument once somebody has asked for it. Behind that, the argument is one way of the action, also if it is a disjunction in which both parts hold. *)
EXTENDS Integers
VARIABLES n, a, b
G(p) == p => p
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 2000 /\ G(a \/ b) /\ n' = n + 1 /\ UNCHANGED <<a, b>>
====
