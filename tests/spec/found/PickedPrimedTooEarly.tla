---- MODULE PickedPrimedTooEarly ----
\* The variable has no value in the next state yet.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == {f \in [0..1 -> 0..2] : f[0] = x' /\ f[1] = n}
Init == x = 0 /\ out = 0
Next == x < 3 /\ out' = Cardinality(F(1)) /\ x' = x + 1
====
