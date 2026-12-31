---- MODULE SetsAndErrors24 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k0
VARIABLES n, out
F(p) == IF p = 2 THEN CHOOSE x \in 2..5 : x \div (x - 3) > 0 ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = <<F(n), n>>
====
