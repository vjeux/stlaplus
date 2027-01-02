---- MODULE WithinTheFirstOrTheSecondName ----
\* Two constants: two instances only differ in the first one, and two only in the second one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinTwoNamesInside WITH K <- 2, Q <- 5
B == INSTANCE WithinTwoNamesInside WITH K <- 3, Q <- 5
C == INSTANCE WithinTwoNamesInside WITH K <- 2, Q <- 6
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!E(j), B!E(j)>> : j \in 1..3, i \in 1..3}, {<<A!E(j), C!E(j)>> : j \in 1..3, i \in 1..3}, {<<C!E(j), B!E(j)>> : j \in 1..3, i \in 1..3}>>
====
