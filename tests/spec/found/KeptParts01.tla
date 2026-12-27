---- MODULE KeptParts01 ----
(* Two conditions of an invariant use the same function. Whether the second one fails depends on what the first one has done with it, also if no variable changes that the second one reads. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v

Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == LET f == [i \in 1..3 |-> IF i = 3 THEN 1 + "a" ELSE i] IN (IF n < 9 THEN f[1] = 1 ELSE TRUE) /\ DOMAIN f = 1..3
====
