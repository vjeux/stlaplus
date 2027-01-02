---- MODULE WithinALet ----
\* The LET has the instance, and puts an argument in place.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Both(x) == LET I == INSTANCE WithinOne WITH K <- x IN <<I!D(1), I!D(1), I!E(1)>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<Both(j), Both(4 - j)>> : j \in 1..3}>>
====
