---- MODULE SetsAndErrors17 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k0
VARIABLES n, out
F(x) == IF x = 2 THEN {} = Nat ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = <<F(n), n>>
====
