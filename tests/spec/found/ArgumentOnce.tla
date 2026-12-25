---- MODULE ArgumentOnce ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
First == [a |-> 0, b |-> 0]
A(r) == n < 30 /\ n' = n + 1 /\ x' = IF n = 20 THEN (IF PrintT(r) THEN 1 ELSE 2) ELSE IF n = 15 THEN (IF r = [a |-> 2, b |-> 1] THEN 3 ELSE 4) ELSE r
Init == n = 0 /\ x = 0
Next == A([b |-> 1, a |-> 2])
====
