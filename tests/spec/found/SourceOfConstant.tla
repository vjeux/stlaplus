---- MODULE SourceOfConstant ----
\* b has the object of the constant Dom. After an error TLC evaluates once more, and writes the position of s \cup Dom into it: without s, that is Dom itself. So the error about b has that position, too.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS n1, n2
VARIABLES n, x, s, b
Dom == {n1, n2, 1}
Init == n = 0 /\ x = n1 /\ s = {} /\ b = Dom
Next == n < 60 /\ n' = n + 1 /\ x' \in (s \cup Dom) /\ s' = (IF n > 8 THEN b \cup {"a"} ELSE s) /\ b' = b
====
