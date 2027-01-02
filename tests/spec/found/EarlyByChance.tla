---- MODULE EarlyByChance ----
\* D draws, so no two of them are the same, also while the constants get their values.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE A
C == RandomElement(1..3)
D(k) == RandomElement(1..1000000) + Cardinality({i \in 1..5 : i # k}) + C
A == Cardinality({D(j) : i \in 1..900, j \in {1}}) > 800
B == Cardinality({D(j) : i \in 1..900, j \in {1}}) > 800
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B>>
        /\ PrintT(out')
====
