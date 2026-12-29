---- MODULE UnchangedInst2 ----
EXTENDS Integers, FiniteSets
CONSTANT k
VARIABLES v, o
S(n) == {f \in [0..1 -> 0..2] : f[0] = v /\ f[1] >= n}
E(n) == ENABLED (v' = 2 /\ UNCHANGED Cardinality(S(n)))
G(n) == ENABLED (v' = k /\ UNCHANGED Cardinality({f \in [0..1 -> 0..2] : f[0] <= v /\ f[1] = n}))
H(n) == ENABLED (v' = k /\ UNCHANGED (\E f \in {f \in [0..1 -> 0..2] : f[0] = v /\ f[1] = n} : f[0] = 1))
====
