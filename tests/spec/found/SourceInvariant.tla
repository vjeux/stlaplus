---- MODULE SourceInvariant ----
\* The same in an invariant.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS n1, n2
VARIABLES n, x, s, b
Dom == {n1, n2, 1}
Init == n = 0 /\ x = n1 /\ s = {} /\ b = Dom
Next == n < 60 /\ n' = n + 1 /\ x' \in (s \cup Dom) /\ UNCHANGED <<s, b>>
Inv == n < 9 \/ b \cup {"a"} # {}
====
