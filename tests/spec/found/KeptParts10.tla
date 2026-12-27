---- MODULE KeptParts10 ----
(* Two conditions of an invariant use the same function. Whether the second one fails depends on what the first one has done with it, also if no variable changes that the second one reads. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v
F == [p \in {1, 2} \X {1} |-> p[1]]
G == {1} \X {"a", "b"}
Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv1 == v = 1 \/ DOMAIN F # G
Inv2 == n # 4 \/ F = F
====
