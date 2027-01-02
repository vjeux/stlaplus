---- MODULE EarlyBeforeItsValue ----
\* A asks for D(1) before C has its value, and B afterwards. Without a value, C is worked out from its text each time, and its members stand as they were written there.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE A
C == {3, 1, 2}
D(k) == ToString(C) \o ToString({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, D(1)>>
        /\ PrintT(out')
====
