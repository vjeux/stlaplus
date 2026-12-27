---- MODULE SharedOrderTuple ----
\* As SharedOrder, for a part of a tuple.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS A_a, m1
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Inv == LET t == <<{A_a, m1, 2}, 1>> IN (b = 1 => Cardinality(t[1]) > 1) /\ (a = 2 => 1 \notin t[1])
====
