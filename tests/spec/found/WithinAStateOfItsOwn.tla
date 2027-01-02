---- MODULE WithinAStateOfItsOwn ----
\* The instance puts something in place of a variable, too: D doesn't read it, and R does.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I == INSTANCE WithinVariables WITH v <- n + 1, K <- 3
J == INSTANCE WithinVariables WITH v <- 7, K <- 4
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<I!D(j), J!D(j)>> : j \in 1..3, i \in 1..3}, {<<I!R(j), J!R(j)>> : j \in 1..3, i \in 1..3}>>
====
