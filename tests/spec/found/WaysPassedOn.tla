---- MODULE WaysPassedOn ----
(* As WaysOfAnArgument, with an operator as the argument: the inner call passes one on that has two ways. *)
EXTENDS Integers
VARIABLE n
RECURSIVE F(_, _)
F(G(_), k) == IF k = 0 THEN G(k) ELSE F(LAMBDA x : n >= x \/ n < 9999, k - 1)
One(x) == TRUE
Init == n = 0
Next == n < 2000 /\ F(One, 1) /\ n' = n + 1
====
