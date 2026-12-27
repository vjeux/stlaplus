---- MODULE KeptErrorInPages ----
\* The code has filled the pages: one state has 19,384 next states. State 16383 is the last one on the second page, which TLC writes to its disk. There the function has become a list, so the error shows it as one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES p, n, f
Init == p = 0 /\ n = 0 /\ f = [q \in {1, 2} \X {1, 2} |-> 0]
Next == \/ p < 5 /\ p' = p + 1 /\ UNCHANGED <<n, f>>
        \/ p = 5 /\ p' = 6 /\ n' \in 0..19383 /\ f' = f
        \/ p = 6 /\ n = 16383 /\ p' = 7 /\ UNCHANGED <<n, f>> /\ f + 1 = 2
====
