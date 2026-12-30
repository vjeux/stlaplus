---- MODULE PickedInAnInstance ----
\* Filters that TLC keeps as they were written, in an instance: their conditions ask for what stands in place of a constant and a variable, also through a definition.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
J(p) == INSTANCE PickedInst WITH k <- p, v <- x
K(p) == INSTANCE PickedInst WITH k <- p, v <- x + 1
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<J(1)!CF(1), J(2)!CF(1), J(3)!CF(0), J(1)!CG(1), K(1)!CG(1), J(1)!A(1), J(2)!A(0), \E f \in J(2)!F(1) : f[0] = 1, K(0)!F(1) = {}>>
====
