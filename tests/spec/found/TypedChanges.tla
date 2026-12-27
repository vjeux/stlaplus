---- MODULE TypedChanges ----
\* x has a value of type A at first, and one of type B from a later state on. Then it can't be compared with A_1 any more.
EXTENDS Integers, FiniteSets
CONSTANTS A_1, B_1
VARIABLES n, x
Init == n = 0 /\ x = A_1
Next == n < 9 /\ n' = n + 1 /\ x' = (IF n = 5 THEN B_1 ELSE x)
Inv == n < 7 \/ x # A_1
====
