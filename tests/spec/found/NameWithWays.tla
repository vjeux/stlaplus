---- MODULE NameWithWays ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, b
P == a \/ b
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 1000 /\ P /\ (P => P) /\ n' = n + 1 /\ UNCHANGED <<a, b>>
====
