---- MODULE WarnedByView ----
\* warnings
(* A view warns for two states that are far from each other. Whoever takes the key of a state once more in between must not be heard. *)
EXTENDS Integers, TLC
VARIABLES n, b
Init == n = 0 /\ b = 0
Next == n < 60 /\ n' = n + 1 /\ b' \in 0..1
V == <<n, IF n \in {20, 50} /\ b = 1 THEN [[i \in 1..2 |-> 0] EXCEPT ![3] = 0] ELSE b, b>>
Say == b = 1 => PrintT(n)
====
