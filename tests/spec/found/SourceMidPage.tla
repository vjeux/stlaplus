---- MODULE SourceMidPage ----
\* As SourceInPages, but there are ten initial states: when the code begins, TLC has taken only some of the page with these. The pages behind it are counted from its end.
EXTENDS Integers, FiniteSets
VARIABLES p, n, s, b
Dom == {1, 2, 3}
Init == p = 0 /\ n \in 0..9 /\ s = {} /\ b = Dom
Next == \/ p < 5 /\ p' = p + 1 /\ UNCHANGED <<n, s, b>>
        \/ p = 5 /\ n = 0 /\ p' = 6 /\ n' \in 0..19383 /\ UNCHANGED <<s, b>>
        \/ p = 6 /\ n = 16383 /\ p' \in {7} /\ (s \cup Dom) # {} /\ n' = n /\ s' = b \cup {"a"} /\ b' = b
====
