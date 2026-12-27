---- MODULE TypedUnion ----
\* The same for a union: TLC asks {y, k} for each member of the other set before it adds it.
EXTENDS Integers, FiniteSets, TLC
CONSTANTS A_1, k, B_1
VARIABLES n, x, y, s
Init == n = 0 /\ x = <<B_1, 1>> /\ y = <<A_1, 1>> /\ s = {}
Next == n < 9 /\ n' = n + 1 /\ UNCHANGED <<x, y>> /\ s' = IF n = 6 THEN {y[1], k} \cup {x[1]} ELSE s
====
