---- MODULE SharedOrderMember ----
\* As SharedOrder, for the member of a set.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS A_a, m1
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Inv == \A s \in {{A_a, m1, 2}} : (b = 1 => Cardinality(s) > 1) /\ (a = 2 => 1 \notin s)
====
