---- MODULE SharedOrderNumber ----
\* As SharedOrder: the first condition only looks at a number, but whoever works it out sorts the set.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS A_a, m1
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
P(s, k) == (b = 1 => k > 1) /\ (a = 2 => 1 \notin s)
Inv == LET q == {A_a, m1, 2} IN P(q, Cardinality(q))
====
