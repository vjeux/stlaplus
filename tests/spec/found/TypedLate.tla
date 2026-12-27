---- MODULE TypedLate ----
\* TLC fails when it compares two model values with different types, and only then: a value of another type stands in the invariant from the start, but it is compared late.
EXTENDS Integers, FiniteSets
CONSTANTS A_1, A_2, B_1
VARIABLES n, x
Init == n = 0 /\ x = A_1
Next == n < 9 /\ n' = n + 1 /\ x' = (IF x = A_1 THEN A_2 ELSE A_1)
Inv == n < 6 \/ x # B_1
====
