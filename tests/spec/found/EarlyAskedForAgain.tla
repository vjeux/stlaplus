---- MODULE EarlyAskedForAgain ----
\* The other way round: D prints as long as C has no value, and from then on it keeps its answers, at the very same call.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE A
C == IF PrintT("C is worked out") THEN 1 ELSE 2
D(k) == C + Cardinality({i \in 1..5 : i # k})
Ask(m) == {D(j) : i \in 1..900, j \in 1..2}
A == {D(j) : i \in 1..150, j \in 1..2}
A2 == Ask(1)
E == <<Ask(1), Ask(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, A2, E>>
        /\ PrintT(out')
====
