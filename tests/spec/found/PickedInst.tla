---- MODULE PickedInst ----
EXTENDS Integers, FiniteSets
CONSTANT k
VARIABLE v
Low(g) == g[0] < k
F(n) == {f \in [0..1 -> 0..2] : Low(f) /\ f[1] = n}
G(n) == {f \in [0..1 -> 0..2] : f[0] = v /\ f[1] = n}
P(n) == {f \in [0..1 -> 0..2] : f[0] = v' /\ f[1] = n}
CF(n) == Cardinality(F(n))
CG(n) == Cardinality(G(n))
CP(n) == Cardinality(P(n))
A(n) == Cardinality({f \in [0..1 -> 0..2] : f[0] = k /\ f[1] = n})
====
