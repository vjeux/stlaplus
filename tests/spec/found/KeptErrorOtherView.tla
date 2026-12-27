---- MODULE KeptErrorOtherView ----
\* The view does not have x. The state in which TLC fails has x = 2, because the constraint leaves out x = 1. But the trace leads to the first next state with that fingerprint, and that has x = 1. The error has to speak of 2.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = 2
Next == n < 60 /\ n' = n + 1 /\ x' \in 1..3 /\ (IF n < 50 THEN TRUE ELSE [i \in {9} |-> 0][x] = 0)
Con == x # 1
Look == n
====
