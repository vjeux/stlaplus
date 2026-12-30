---- MODULE PickedInARecursion ----
\* The condition calls the definition again that the filter stands in, and other filters in it stand for tuples of functions.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
RECURSIVE R(_, _)
R(n, m) == Cardinality({f \in [0..1 -> 0..2] : f[0] = n /\ (IF m = 0 THEN TRUE ELSE R(f[1], m - 1) >= 0) /\ (LET Op(q) == q + n IN Op(f[1])) < 3 /\ (\E <<g, h>> \in {<<g, h>> \in {<<f, n>>, <<f, m>>} : g[0] = n} : h = n)})
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<R(0, 1), R(1, 1), R(x, 2)>>
====
