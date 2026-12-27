---- MODULE KeptErrorOnDisk ----
\* As above, but the state was on TLC's disk before the error. There the function has become a list, so the error shows it as one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, k, f
Init == n = 0 /\ k = 0 /\ f = [p \in {1, 2} \X {1, 2} |-> 0]
Next == \/ k = 0 /\ k' = 1 /\ n' \in 1..20000 /\ f' = f
        \/ k \in 1..2 /\ k' = k + 1 /\ UNCHANGED <<n, f>> /\ (IF n = 9000 /\ k = 2 THEN f + 1 = 2 ELSE TRUE)
====
