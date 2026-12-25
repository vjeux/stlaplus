---- MODULE UnsortedDomain ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
K == [r \in {[b |-> 2, a |-> 1]} |-> 5]
Init == n = 0 /\ x = 0
Next == n < 60 /\ n' = n + 1 /\ x' = IF n = 50 THEN (IF PrintT(ToString(K)) THEN 1 ELSE 2) ELSE IF n = 1000 /\ K = K THEN 3 ELSE 0
====
