---- MODULE EarlyThatFails ----
\* C has no value: it prints, and then it fails. So it does that again for everybody who asks. D(1) never asks for it, D(2) does.
EXTENDS Integers, Sequences, FiniteSets, TLC
C == IF PrintT("C is worked out") THEN 1 \div 0 ELSE 1
D(k) == IF k > 1 THEN C + Cardinality({i \in 1..5 : i # k}) ELSE Cardinality({i \in 1..5 : i # k})
A == <<{D(1 + 0 * i) : i \in 1..900}, {D(j) : i \in 1..900, j \in {1}}>>
B == <<{D(j) : i \in 1..900, j \in {1}}, {D(j) : i \in 1..3, j \in {1, 2}}>>
E == <<D(1), D(2), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, D(1)>>
        /\ PrintT(out')
====
