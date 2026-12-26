---- MODULE WaysThroughLet ----
(* An operator that uses itself stands in a LET of another one, and reads the argument of that one. *)
EXTENDS Integers
VARIABLE n
Op(p) == LET RECURSIVE G(_) G(k) == IF k = 0 THEN p ELSE G(k - 1) IN G(1)
RECURSIVE H(_)
H(k) == IF k = 0 THEN Op(TRUE) /\ Op(n >= 0 \/ n < 9999) ELSE H(k - 1)
Init == n = 0
Next == n < 2000 /\ H(1) /\ n' = n + 1
====
