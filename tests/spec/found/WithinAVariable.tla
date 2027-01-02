---- MODULE WithinAVariable ----
\* A variable of the specification stands in place of the constant, so it has another value in each state.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I == INSTANCE WithinOne WITH K <- n
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<I!D(j), I!D(j)>> : j \in 1..3, i \in 1..3}, {<<I!E(j), I!E(j)>> : j \in 1..3, i \in 1..3}>>
====
