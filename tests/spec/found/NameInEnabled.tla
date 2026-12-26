---- MODULE NameInEnabled ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, b
V == n * 2
E == ENABLED (n' = V + 1 /\ V < 20)
Init == n = 0 /\ a = TRUE /\ b = TRUE
Next == n < 1000 /\ (E => V < 20) /\ n' = n + 1 /\ V = 2 * n /\ UNCHANGED <<a, b>>
====
