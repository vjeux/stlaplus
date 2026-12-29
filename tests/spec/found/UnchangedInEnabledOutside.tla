---- MODULE UnchangedInEnabledOutside ----
\* The same outside of an instance.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
S(n) == {f \in [0..1 -> 0..2] : f[0] = x /\ f[1] >= n}
E(n, k) == ENABLED (x' = k /\ UNCHANGED Cardinality(S(n)))
G(n, k) == ENABLED (x' = k /\ UNCHANGED (\E f \in {f \in [0..1 -> 0..2] : f[0] = x /\ f[1] = n} : f[0] = 1))
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<E(0, 1), E(0, 7), G(1, 0), G(1, 1), G(x, 1)>>
====
