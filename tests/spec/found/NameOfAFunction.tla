---- MODULE NameOfAFunction ----
(* A definition that makes a function is worked out once for each place, and TLC can compare it with itself. *)
EXTENDS Integers
VARIABLES n, a, b
F == [x \in 1..3 |-> x + n]
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 1000 /\ n' = (IF F[1] = n + 1 THEN F[1] ELSE F[2]) /\ F = F /\ F[3] = n + 3 /\ UNCHANGED <<a, b>>
====
