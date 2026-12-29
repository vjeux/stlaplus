---- MODULE NumberInEnabledBelow ----
\* The same through another definition.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLES x, out
F(a) == ENABLED (a /\ x' = 1)
G(a) == F(a)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<G(TRUE), IF x = 1 THEN \E i \in {3} : G(i) ELSE 0>>
====
