---- MODULE NameOfALet ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, b
P == a \/ b
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == LET Q == a \/ b IN n < 1000 /\ (Q => Q) /\ P /\ n' = n + 1 /\ UNCHANGED <<a, b>>
====
