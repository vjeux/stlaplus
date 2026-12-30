---- MODULE PickedStep ----
EXTENDS Integers, FiniteSets
CONSTANT k
VARIABLES v, o
Q(n) == n = v'
W(n) == \E g \in {0, 1} : n = v' - g
Step == v < 2 /\ v' = v + 1 /\ o' = <<Cardinality({f \in [0..1 -> 0..2] : f[0] = k /\ Q(f[1])}), Cardinality({f \in [0..1 -> 0..2] : W(f[1]) /\ f[0] = v}), \E f \in {f \in [0..1 -> 0..2] : f[0] = v'} : f[1] = v>>
====
