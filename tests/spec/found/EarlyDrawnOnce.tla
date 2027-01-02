---- MODULE EarlyDrawnOnce ----
\* C draws: until it has its value, each one who asks gets another number.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE A
C == RandomElement(1..1000000)
D(k) == C + 0 * Cardinality({i \in 1..5 : i # k})
A == Cardinality({D(j) : i \in 1..900, j \in {1}}) > 800
B == Cardinality({D(j) : i \in 1..900, j \in {1}})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B>>
        /\ PrintT(out')
====
