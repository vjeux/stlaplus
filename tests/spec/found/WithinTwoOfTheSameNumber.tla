---- MODULE WithinTwoOfTheSameNumber ----
\* TRUE and -7 have the same number in the question (`Itself.key`). So whoever only compares the numbers of two instances takes one for the other.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Yes == TRUE
Less == -7
A == INSTANCE WithinLikeKeys WITH K <- Yes
B == INSTANCE WithinLikeKeys WITH K <- Less
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!E(j), B!E(j)>> : j \in 1..3, i \in 1..3}, {<<B!E(j), A!E(j)>> : j \in 1..3, i \in 1..3}>>
====
