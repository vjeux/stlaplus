---- MODULE PickedAct ----
EXTENDS Integers, FiniteSets
CONSTANT k
VARIABLES v, o
Both(g, m) == g[0] < m /\ g[1] < m /\ m > 0
Step == v < 2 /\ v' = v + 1 /\ o' = Cardinality({f \in [0..1 -> 0..2] : Both(f, k)})
====
