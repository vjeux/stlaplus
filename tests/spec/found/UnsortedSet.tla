---- MODULE UnsortedSet ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = {}
Next == n < 20 /\ n' = n + 1 /\ x' = {5, n % 5}
Con == n < 12 \/ "a" \in x
====
