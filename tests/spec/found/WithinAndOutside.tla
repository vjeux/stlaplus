---- MODULE WithinAndOutside ----
\* The same module by EXTENDS and as an instance: outside, K is the constant of the configuration.
EXTENDS WithinOne
VARIABLES n, out
I == INSTANCE WithinOne WITH K <- 2
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<D(j), I!D(j)>> : j \in 1..3, i \in 1..3}, {<<I!E(j), E(j)>> : j \in 1..3, i \in 1..3}>>
====
