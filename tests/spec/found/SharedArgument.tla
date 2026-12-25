---- MODULE SharedArgument ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
First == [a |-> 0, b |-> 0]
A(r) == \/ n < 30 /\ n' = n + 1 /\ x' = r
        \/ n < 30 /\ n % 5 = 0 /\ PrintT(r) /\ n' = n + 1 /\ x' = 0
Init == n = 0 /\ x = 0
Next == A([b |-> n, a |-> 1])
====
