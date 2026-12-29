---- MODULE WithOperators ----
\* A constant that is an operator is replaced by a definition and by a LAMBDA.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Dbl(a) == 2 * a + 1
J == INSTANCE WithOperatorsIn WITH F <- Dbl, k <- 5, v <- y
K(p) == INSTANCE WithOperatorsIn WITH F <- LAMBDA z : z + 7, k <- 2, v <- p
Ask(q) == <<J!D(q), J!E(q), J!G(q), K(3)!D(q), K(q)!G(1)>>
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 5 /\ out' = Ask(x)
====
