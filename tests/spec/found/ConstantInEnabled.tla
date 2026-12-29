---- MODULE ConstantInEnabled ----
\* The same with a constant.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLES x, out
F(a) == ENABLED (a /\ x' = 1)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<F(TRUE), IF x = 1 THEN F(c) ELSE 0>>
====
