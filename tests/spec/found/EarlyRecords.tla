---- MODULE EarlyRecords ----
\* Records come out as they were written, and whoever asks for their DOMAIN sorts them. That one is sorted from then on, and not the one that the next question gets.
EXTENDS Integers, Sequences, FiniteSets, TLC
First == [a |-> 0, z |-> 0]
R(k) == [z |-> k, a |-> Cardinality({i \in 1..5 : i # k})]
A == <<{ToString(R(j)) : i \in 1..900, j \in 1..2}, ToString(R(1)), R(1).a>>
B == LET r == R(1) IN <<ToString(r), DOMAIN r, ToString(r), ToString(R(1)), A>>
E == <<B, ToString(R(1)), R(1) = R(1), ToString(R(1))>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, E, ToString(R(1))>>
        /\ PrintT(out')
====
