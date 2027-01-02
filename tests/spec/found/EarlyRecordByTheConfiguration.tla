---- MODULE EarlyRecordByTheConfiguration ----
\* TLC works out the three definitions for C1, C2 and C3 before all others, one after the other. D asks for Op2, which has its value from the second one on.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS C1, C2, C3
First == [a |-> 0, z |-> 0]
Op2 == [z |-> 1, a |-> 2]
D(k) == ToString(Op2) \o ToString({i \in 1..5 : i # k})
Op1 == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
Op3 == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<C1, C2, C3, Op1, Op2, Op3>>
        /\ PrintT(out')
====
