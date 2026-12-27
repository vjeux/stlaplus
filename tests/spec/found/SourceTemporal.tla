---- MODULE SourceTemporal ----
\* As SourceOfConstant, with the error in a temporal property.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS n1, n2
VARIABLES n, x, s, b
Dom == {n1, n2, 1}
Init == n = 0 /\ x = n1 /\ s = {} /\ b = Dom
Next == n < 60 /\ n' = n + 1 /\ x' \in (s \cup Dom) /\ UNCHANGED <<s, b>>
Spec == Init /\ [][Next]_<<n, x, s, b>> /\ WF_n(Next)
Late == <>(n > 50 /\ b \cup {"a"} = {})
====
