---- MODULE UnchangedInEnabledFilter ----
\* The same with filters that TLC keeps as they were written. Without the instance's own variable, the condition fails.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
J(p) == INSTANCE UnchangedInst2 WITH k <- p, v <- x, o <- out
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<J(1)!E(0), J(1)!G(1), J(0)!G(1), J(1)!H(0), J(0)!H(0), J(9)!E(1)>>
====
