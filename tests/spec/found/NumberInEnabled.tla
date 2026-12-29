---- MODULE NumberInEnabled ----
\* An argument that is only a name with a value: TLC says where it stands when it isn't a condition in ENABLED, so it needs the expression.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLES x, out
F(a) == ENABLED (a /\ x' = 1)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<F(TRUE), IF x = 1 THEN \E i \in {3} : F(i) ELSE 0>>
====
