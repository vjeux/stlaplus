---- MODULE WithinTwoInstances ----
\* The same module with 2 and with 5 in place of its constant, asked for the same in the same step.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinOne WITH K <- 2
B == INSTANCE WithinOne WITH K <- 5
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!D(j), B!D(j)>> : j \in 1..3, i \in 1..3}, {<<B!E(j), A!E(j)>> : j \in 1..3, i \in 1..3}, {<<A!D(j), A!D(j)>> : j \in 1..3, i \in 1..3}>>
====
