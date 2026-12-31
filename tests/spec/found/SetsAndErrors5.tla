---- MODULE SetsAndErrors5 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k0
VARIABLES n, out
F(x) == IF x = 2 THEN LET s == {1, 2} IN Cardinality(s) = 2 /\ "a" \in s ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = <<F(n), n>>
====
