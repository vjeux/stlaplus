---- MODULE PickedWithAnOperator ----
\* An operator stands in place of a constant, and a definition that the condition calls asks for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
Plus(a) == a + 1
Times(a) == a * x
J(p) == INSTANCE PickedOp WITH k <- p, Op <- Plus
K(p) == INSTANCE PickedOp WITH k <- p, Op <- Times
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<J(1)!F(2), J(0)!F(2), J(1)!H(2), K(1)!F(2), K(0)!H(2), K(x)!F(3)>>
====
