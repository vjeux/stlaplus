---- MODULE PickedTupleOfAnotherLength ----
\* The same, and one member has another length.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
G(n) == {<<p, q>> \in UNION {{<<1, 2>>, <<3>>}, {<<2, n>>}} : p > q}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = Cardinality(G(1))
====
