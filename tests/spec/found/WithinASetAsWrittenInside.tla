---- MODULE WithinASetAsWrittenInside ----
\* The value is a set that TLC keeps as it was written, and the definitions of the instance ask each other. In the third state somebody sorts it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
U == UNION {{3, 0}, 1..2}
I == INSTANCE WithinSets WITH K <- U
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<I!E(j), I!E(j)>> : j \in 1..3, i \in 1..3}, n = 2 /\ U = 0..3, {<<I!E(j), I!E(j)>> : j \in 1..3, i \in 1..3}>>
====
