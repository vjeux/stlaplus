---- MODULE WithinNamesInAnotherOrder ----
\* Two modules have the same two constants in another order, and the values are the other way round, too: so the values alone look the same.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinKBeforeQ WITH K <- 2, Q <- 5
B == INSTANCE WithinQBeforeK WITH K <- 5, Q <- 2
A2 == INSTANCE WithinTwoNamesInside WITH K <- 2, Q <- 5
B2 == INSTANCE WithinTwoNamesInside WITH Q <- 2, K <- 5
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!E(j), B!E(j)>> : j \in 1..3, i \in 1..3}, {<<B!E(j), A!E(j)>> : j \in 1..3, i \in 1..3}, {<<A2!E(j), B2!E(j)>> : j \in 1..3, i \in 1..3}, {<<B2!E(j), A2!E(j)>> : j \in 1..3, i \in 1..3}>>
====
