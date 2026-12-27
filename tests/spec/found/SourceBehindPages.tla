---- MODULE SourceBehindPages ----
\* The same for state 16384, the first one on the last page. TLC never writes that page, so b still is the object of Dom, and the error has that position.
EXTENDS Integers, FiniteSets
VARIABLES p, n, s, b
Dom == {1, 2, 3}
Init == p = 0 /\ n = 0 /\ s = {} /\ b = Dom
Next == \/ p < 5 /\ p' = p + 1 /\ UNCHANGED <<n, s, b>>
        \/ p = 5 /\ p' = 6 /\ n' \in 0..19383 /\ UNCHANGED <<s, b>>
        \/ p = 6 /\ n = 16384 /\ p' \in {7} /\ (s \cup Dom) # {} /\ n' = n /\ s' = b \cup {"a"} /\ b' = b
====
