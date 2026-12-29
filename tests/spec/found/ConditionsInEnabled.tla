---- MODULE ConditionsInEnabled ----
\* Conditions as arguments, in ENABLED.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLES x, out
F(a) == ENABLED (a /\ x' = 1)
G(a) == F(a)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<F(TRUE), F(FALSE), \E i \in {TRUE, FALSE} : F(i), G(TRUE), \A i \in {TRUE} : G(i)>>
====
