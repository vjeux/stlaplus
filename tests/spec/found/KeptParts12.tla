---- MODULE KeptParts12 ----
(* Two conditions of an invariant use the same function. Whether the second one fails depends on what the first one has done with it, also if no variable changes that the second one reads. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v
F == [p \in {1, 2} \X {1} |-> p[1]]
G == {1} \X {"a", "b"}
Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv1 == LET f == [i \in 1..3 |-> IF i = 3 THEN 1 + "a" ELSE i] IN (n < 9 => f[1] = 1) /\ (\A x \in {1, 2} : v = x \/ DOMAIN f = 1..3)
Inv2 == TRUE
====
