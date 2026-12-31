---- MODULE SetsAndErrors26 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k0
VARIABLES n, out
F(p) == IF p = 2 THEN \E x \in {1, "a"} : TRUE ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = <<F(n), n>>
====
