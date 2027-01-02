---- MODULE WithinAParameter ----
\* One instance, and each call puts something else in place: I(j)!D(k).
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I(x) == INSTANCE WithinOne WITH K <- x
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{I(j)!D(k) : j \in 1..3, k \in 1..3}, {<<I(j)!E(k), I(k)!E(j)>> : j \in 1..3, k \in 1..3}>>
====
