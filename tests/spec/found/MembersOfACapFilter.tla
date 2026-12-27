---- MODULE MembersOfACapFilter ----
(* The same in another place. *)
EXTENDS Integers, FiniteSets
CONSTANTS m1, m2, m3
VARIABLES n, x, y
F == [0..2 -> {2, 0}] \cap [{0, 1, 2} -> 1..2]
T == <<{}, {z \in F : TRUE}>>
U == Cardinality(T[2]) > 0
Init == n = 0 /\ x = [z \in {m1, m2, m3} |-> 0] /\ y = 0
Next == n < 40 /\ n' = n + 1 /\ x' = x /\ y' = IF n = 9 /\ x \in T[2] THEN 1 ELSE 0
====
