---- MODULE SharedOrderRecord ----
\* As SharedOrder, for the field of a record.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS A_a, m1
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Inv == LET r == [c |-> {A_a, m1, 2}, d |-> 1] IN (b = 1 => Cardinality(r.c) > 1) /\ (a = 2 => 1 \notin r.c)
====
