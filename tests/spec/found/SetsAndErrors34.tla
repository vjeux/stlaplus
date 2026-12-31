---- MODULE SetsAndErrors34 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k0
VARIABLES n, out
F(p) == IF p = 2 THEN <<1>> \in DOMAIN [x \in {1, 2} |-> x] ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = <<F(n), n>>
====
