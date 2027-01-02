---- MODULE WithinAnotherWithItsName ----
\* An instance inside of an instance, and the inner one gets the very value of the outer one. G has one more, with its argument: then the innermost K counts.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinOuterName WITH P <- 2
B == INSTANCE WithinOuterName WITH P <- 4
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!F(j), B!F(j)>> : j \in 1..3, i \in 1..3}, {<<A!G(j, 3), B!G(j, 2), A!G(j, 4)>> : j \in 1..3}>>
====
