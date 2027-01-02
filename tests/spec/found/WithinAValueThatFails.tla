---- MODULE WithinAValueThatFails ----
\* What stands in place of Q can't be worked out, but D never asks for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I == INSTANCE WithinNobodyAsks WITH K <- 2, Q <- 1 \div (n - n)
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<I!D(j), I!D(j)>> : j \in 1..3, i \in 1..3}>>
====
