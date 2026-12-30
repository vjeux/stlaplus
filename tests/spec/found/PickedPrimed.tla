---- MODULE PickedPrimed ----
\* Conditions with a variable in the next state and in this one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == {f \in [0..1 -> 0..2] : f[0] = x' /\ f[1] = n}
G(n) == {f \in [0..1 -> 0..2] : f[0] = x /\ f[1] = n}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' \in {x, x + 1} /\ out' = <<Cardinality(F(1)), Cardinality(G(1)), F(0) = G(0), \E f \in F(2) : f[0] = x'>>
====
