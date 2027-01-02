---- MODULE WithinOneThatPrints ----
\* A definition of the instance prints, and another one doesn't.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I == INSTANCE WithinThatPrints WITH K <- 2
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<I!D(1), I!D(1), {<<I!E(j), I!E(j)>> : j \in 1..3, i \in 1..3}>>
====
