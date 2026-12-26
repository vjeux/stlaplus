---- MODULE WaysOfAnArgument ----
(* An operator that uses itself as a condition in an action: the inner call passes on something that is true in two ways, and TLC makes a next state for each. With enough states for the usual number of states before there is code. *)
EXTENDS Integers
VARIABLE n
RECURSIVE F(_, _)
F(p, k) == IF k = 0 THEN p ELSE F(n >= 0 \/ n < 9999, k - 1)
Init == n = 0
Next == n < 2000 /\ F(TRUE, 1) /\ n' = n + 1
====
