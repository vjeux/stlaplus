---- MODULE AnswersInAnInstance ----
\* What an instance puts in place of a constant or a variable counts like an argument.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
J(p) == INSTANCE AnswersInst WITH k <- p, v <- x
K(p, q) == INSTANCE AnswersInst WITH k <- p, v <- q
T(n) == <<J(1)!F(n), J(2)!F(n), J(3)!F(n), J(1)!G(n), K(0, 1)!G(n), K(0, 2)!G(n), K(0, y)!G(n), K(2, x)!H(3), K(1, y)!H(3)>>
Asked(z) == IF z > 90 THEN <<>> ELSE <<T(2), T(2), T(z), J(1)!F(2), J(3)!F(2), K(2, 2)!H(2), K(2, 1)!H(2)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
