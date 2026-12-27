---- MODULE SourceOtherAction ----
\* The first action gives b the object of the constant D, by a union with an empty set. In the state that fails TLC does this action first, and writes the place of the union into D. So the error in the second action, a comparison with b, has that place.
EXTENDS Integers, FiniteSets
VARIABLES n, s, b
D == {1, 2}
Init == n = 0 /\ s = {} /\ b = {}
Next == \/ n < 60 /\ n' = n + 1 /\ s' = s /\ b' = (s \cup D)
        \/ n = 20 /\ n' = 99 /\ s' = s /\ b' = (IF [i \in {1} |-> 0] \in b THEN {} ELSE b)
====
