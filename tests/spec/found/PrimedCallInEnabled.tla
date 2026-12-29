---- MODULE PrimedCallInEnabled ----
\* A call with a prime behind it, in ENABLED.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLES x, out
H(a) == a + 1
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<\E i \in {1, 2} : ENABLED (x' = 1 /\ (H(i))' = 3), IF x = 1 THEN ENABLED (x' = 5 /\ (H(x))' = 6) ELSE 0>>
====
