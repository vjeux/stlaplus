---- MODULE ManyAtOnce ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n \in 0..299999 /\ x = 0
Next == x < 1 /\ x' = x + 1 /\ n' = n \div 1000
====
