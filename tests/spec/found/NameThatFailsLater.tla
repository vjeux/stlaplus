---- MODULE NameThatFailsLater ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, b
F == [x \in 1..3 |-> IF x = 3 THEN 1 = "a" ELSE x + n]
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 1000 /\ n' = F[1] /\ UNCHANGED <<a, b>> /\ F = F
====
