---- MODULE PickedOp ----
EXTENDS Integers, FiniteSets
CONSTANTS k, Op(_)
G(a) == Op(a) + k
F(n) == Cardinality({f \in [0..1 -> 0..2] : G(f[0]) = n})
H(n) == Cardinality({f \in [0..1 -> 0..2] : Op(f[0]) = n})
====
