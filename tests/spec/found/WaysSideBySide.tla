---- MODULE WaysSideBySide ----
(* Two calls side by side, the second one with a disjunction. *)
EXTENDS Integers
VARIABLE n
RECURSIVE F(_, _)
F(p, k) == IF k = 0 THEN p ELSE F(p, k - 1)
G(x) == F(TRUE, 1) /\ F(x, 1)
RECURSIVE H(_)
H(k) == IF k = 0 THEN G(n >= 0 \/ n < 9999) ELSE H(k - 1)
Init == n = 0
Next == n < 2000 /\ H(1) /\ n' = n + 1
====
