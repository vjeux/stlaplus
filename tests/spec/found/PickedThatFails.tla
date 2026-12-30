---- MODULE PickedThatFails ----
\* An argument of the definition around the filter fails, but only for a member that asks for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n, m) == {f \in [0..1 -> 0..2] : f[0] = n /\ f[1] = m}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<Cardinality(F(9, Head(<<>>))), IF x = 1 THEN Cardinality(F(1, Head(<<>>))) ELSE 0>>
====
