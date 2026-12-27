---- MODULE SourceInPages ----
\* As SourceOfConstant, and the code has filled the pages: one state has 19,384 next states. State 16383 is the last one on the second page, which TLC writes to its disk. What comes back is no longer the object of the constant Dom, so the error about b has no position from s \cup Dom.
EXTENDS Integers, FiniteSets
VARIABLES p, n, s, b
Dom == {1, 2, 3}
Init == p = 0 /\ n = 0 /\ s = {} /\ b = Dom
Next == \/ p < 5 /\ p' = p + 1 /\ UNCHANGED <<n, s, b>>
        \/ p = 5 /\ p' = 6 /\ n' \in 0..19383 /\ UNCHANGED <<s, b>>
        \/ p = 6 /\ n = 16383 /\ p' \in {7} /\ (s \cup Dom) # {} /\ n' = n /\ s' = b \cup {"a"} /\ b' = b
====
