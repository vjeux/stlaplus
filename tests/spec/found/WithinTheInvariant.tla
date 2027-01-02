---- MODULE WithinTheInvariant ----
\* An invariant and the next-state relation ask the same instances, and the invariant puts something else in place.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinOne WITH K <- 2
B == INSTANCE WithinOne WITH K <- 5
Inv == {<<A!E(j), B!E(j)>> : j \in 1..3} = {<<A!E(j), B!E(j)>> : j \in 1..3}
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<B!E(j), A!E(j)>> : j \in 1..3, i \in 1..3}>>
====
