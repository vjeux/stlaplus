---- MODULE SourceView ----
\* The same with a VIEW that does not have x.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS n1, n2
VARIABLES n, x, s, b
Dom == {n1, n2, 1}
Init == n = 0 /\ x = n1 /\ s = {} /\ b = Dom
Next == n < 60 /\ n' = n + 1 /\ x' \in (s \cup Dom) /\ s' = (IF n > 8 THEN b \cup {<<x>>, "a"} ELSE s) /\ b' = b
Look == <<n, s, b>>
====
