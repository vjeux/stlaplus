---- MODULE WithinItselfAgain ----
\* The module has the constant of another one by EXTENDS, and an instance of that one, too. So the same name K stands in the chain twice, and the last one counts.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinExtended WITH K <- 2
B == INSTANCE WithinExtended WITH K <- 3
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!F(j, 3), B!F(j, 2), A!F(j, 2), B!F(j, 5)>> : j \in 1..3, i \in 1..2}>>
====
