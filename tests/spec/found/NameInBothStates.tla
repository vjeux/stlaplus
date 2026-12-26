---- MODULE NameInBothStates ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, b
V == n * 2
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 1000 /\ n' = n + 1 /\ V' = V + 2 /\ V = 2 * n /\ UNCHANGED <<a, b>>
====
