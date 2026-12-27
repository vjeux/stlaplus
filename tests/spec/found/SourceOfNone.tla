---- MODULE SourceOfNone ----
\* The same with a set that is written out: then TLC has two objects, and the error about b has no position from s \cup Dom.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS n1, n2
VARIABLES n, x, s, b
Dom == {n1, n2, 1}
Init == n = 0 /\ x = n1 /\ s = {} /\ b = {n1, n2, 1}
Next == n < 60 /\ n' = n + 1 /\ x' \in (s \cup Dom) /\ s' = (IF n > 8 THEN b \cup {"a"} ELSE s) /\ b' = b
====
