---- MODULE EarlyAfterAFailure ----
\* A fails in the middle, after D has given its first answers. TLC takes no notice of that: A has no value, and B begins.
EXTENDS Integers, Sequences, FiniteSets, TLC
C == 7
D(k) == C + Cardinality({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..900, j \in 1..2}, 1 \div 0>>
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<B, D(1)>>
        /\ PrintT(out')
====
