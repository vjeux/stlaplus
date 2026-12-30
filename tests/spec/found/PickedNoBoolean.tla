---- MODULE PickedNoBoolean ----
\* The condition is a number for one of the members.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == {f \in [0..1 -> 0..2] : IF f[0] = n THEN f[1] ELSE TRUE}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<Cardinality(F(9)), IF x = 1 THEN Cardinality(F(1)) ELSE 0>>
====
