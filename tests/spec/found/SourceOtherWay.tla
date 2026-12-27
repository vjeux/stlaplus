---- MODULE SourceOtherWay ----
\* The same, but TLC has done the union only for other states: on the way to the one that fails, and aside of it. While it searches it writes no places, so the error has none.
EXTENDS Integers, FiniteSets
VARIABLES n, s, b
D == {1, 2}
Init == n = 0 /\ s = {} /\ b = {}
Next == \/ n = 0 /\ n' = 1 /\ s' = s /\ b' = (s \cup D)
        \/ n \in 1..59 /\ n' = n + 1 /\ s' = s /\ b' = b
        \/ n = 5 /\ n' = 200 /\ s' = s /\ b' = (s \cup D)
        \/ n = 20 /\ n' = 99 /\ s' = s /\ b' = (IF [i \in {1} |-> 0] \in b THEN {} ELSE b)
====
