---- MODULE KeptParts05 ----
(* Two conditions of an invariant use the same function. Whether the second one fails depends on what the first one has done with it, also if no variable changes that the second one reads. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v
F(x) == [i \in 1..3 |-> IF i = 3 /\ n = 12 THEN x + "a" ELSE i]
Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == (n < 9 => F(1)[1] = 1) /\ DOMAIN F(1) = 1..3
====
