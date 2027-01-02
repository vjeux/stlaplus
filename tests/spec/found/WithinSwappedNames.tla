---- MODULE WithinSwappedNames ----
\* Two constants, with their values the other way round in the other instance.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinTwoNames WITH K <- 2, Q <- 5
B == INSTANCE WithinTwoNames WITH K <- 5, Q <- 2
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!D(j), B!D(j)>> : j \in 1..3, i \in 1..3}>>
====
