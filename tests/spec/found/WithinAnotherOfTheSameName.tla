---- MODULE WithinAnotherOfTheSameName ----
\* Both have a constant K. Inside, the inner one counts, and it is one more.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinSame WITH K <- 2
B == INSTANCE WithinSame WITH K <- 3
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!F(j), B!F(j)>> : j \in 1..3, i \in 1..3}, {<<B!F(j), A!In!E(j)>> : j \in 1..3, i \in 1..3}>>
====
