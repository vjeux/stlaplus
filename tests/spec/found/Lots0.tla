---- MODULE Lots0 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
VARIABLE y
Init == n = 0 /\ x = {{}} /\ y = {1}
Next == n < 60 /\ n' = n + 1 /\ y' = {n % 3} /\ x' = SUBSET y
====
