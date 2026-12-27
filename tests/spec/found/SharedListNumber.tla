---- MODULE SharedListNumber ----
\* As SharedList: the first condition only needs a number, but whoever works it out lists the set.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Inv == LET s == {x \in SUBSET {1, 2} : Cardinality(x) > 7} k == Cardinality(s) IN (b = 1 => k >= 0) /\ (a = 2 => 5 \notin s)
====
