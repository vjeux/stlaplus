---- MODULE EarlyLoopBeforeItsValue ----
\* L has a loop that asks for C, before C has its value and afterwards. L has four arguments, so nobody asks for an answer of L itself. A has asked D so often that it is known by then that nothing in C can change.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE A, A2
First == [a |-> 0, z |-> 0]
C == [z |-> 1, a |-> 2]
D(k) == ToString(C) \o ToString({i \in 1..5 : i # k})
L(k, l, m, n) == [i \in 1..3 |-> ToString(C) \o ToString(i + k)]
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
A2 == {L(j, 0, 0, 0) : i \in 1..9, j \in 1..2}
B == {L(j, 0, 0, 0) : i \in 1..9, j \in 1..2}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, A2, B, L(1, 0, 0, 0)>>
        /\ PrintT(out')
====
