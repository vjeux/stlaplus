---- MODULE WithinAnother ----
\* An instance inside of an instance: what the outer one puts in place goes into what the inner one does.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinOuter WITH P <- 2
B == INSTANCE WithinOuter WITH P <- 4
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!F(j), B!F(j)>> : j \in 1..3, i \in 1..3}, {<<A!In!D(j), B!In!D(j)>> : j \in 1..3, i \in 1..3}>>
====
