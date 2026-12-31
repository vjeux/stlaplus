---- MODULE SetsAndErrors27 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k0
VARIABLES n, out
F(p) == IF p = 2 THEN \A x \in {3, 1, 2} : x = "a" ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = <<F(n), n>>
====
