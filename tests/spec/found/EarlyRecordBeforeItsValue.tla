---- MODULE EarlyRecordBeforeItsValue ----
\* Without a value, C is made from its text each time, and ToString shows its fields as they are written there. Its value has them in order, and nothing in that can change any more. So D may keep its answers before and afterwards, but not from before to afterwards.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE A
First == [a |-> 0, z |-> 0]
C == [z |-> 1, a |-> 2]
D(k) == ToString(C) \o ToString({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, D(1)>>
        /\ PrintT(out')
====
