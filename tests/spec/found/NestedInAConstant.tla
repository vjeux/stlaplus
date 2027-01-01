---- MODULE NestedInAConstant ----
EXTENDS Integers, FiniteSets
\* A constant in which the same set stands 2^26 times, as 27 objects. TLC lists each of them once. Whoever copied it came to no end.
VARIABLES n, v
RECURSIVE F(_)
F(k) == IF k = 0 THEN [a : {1, 2}] ELSE LET x == F(k - 1) IN IF Cardinality(x) > 0 THEN x \cup x ELSE {}
C == F(26)
Init == n = 0 /\ v = {}
Next == n < 20 /\ n' = n + 1 /\ v' = C \cup {[a |-> n]}
Inv == [a |-> 1] \in C /\ Cardinality(v) < 4
====
