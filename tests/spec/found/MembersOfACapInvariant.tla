---- MODULE MembersOfACapInvariant ----
(* The same in another place. *)
EXTENDS Integers, FiniteSets, TLC
CONSTANTS m1, m2, m3
VARIABLES n, x
F == {z \in [0..2 -> {2, 0}] \cap [{0, 1, 2} -> 1..2] : TRUE}
Init == n = 0 /\ x = [z \in {m1, m2, m3} |-> 0]
Next == n < 40 /\ n' = n + 1 /\ x' = x
Inv == n < 9 \/ x \notin F
U == Cardinality(F) > 0
====
