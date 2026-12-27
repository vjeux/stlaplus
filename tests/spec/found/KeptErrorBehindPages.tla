---- MODULE KeptErrorBehindPages ----
\* The same for state 16384, the first one on the last page. TLC never writes that page, so the error shows the function as it was written.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES p, n, f
Init == p = 0 /\ n = 0 /\ f = [q \in {1, 2} \X {1, 2} |-> 0]
Next == \/ p < 5 /\ p' = p + 1 /\ UNCHANGED <<n, f>>
        \/ p = 5 /\ p' = 6 /\ n' \in 0..19383 /\ f' = f
        \/ p = 6 /\ n = 16384 /\ p' = 7 /\ UNCHANGED <<n, f>> /\ f + 1 = 2
====
