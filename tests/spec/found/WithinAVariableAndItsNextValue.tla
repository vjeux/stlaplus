---- MODULE WithinAVariableAndItsNextValue ----
\* The same in this state and in the next one, in one step.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I == INSTANCE WithinOne WITH K <- n
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<I!E(j), I!E(j)>> : j \in 1..3, i \in 1..3}, I!E(1), I!E(1), I!E(1)', I!E(1)'>>
====
