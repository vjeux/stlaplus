---- MODULE NameOverNat ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, b
F == [x \in Nat |-> x + n]
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 1000 /\ n' = F[1] /\ F[2] = n + 2 /\ UNCHANGED <<a, b>>
====
