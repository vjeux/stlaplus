---- MODULE LargeTableauStops ----
\* A tableau with 97 nodes. A finite behavior is enough for a counterexample, so TLC ends the search as soon as it has one.
EXTENDS Integers
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 0..1
Up == n < 4 /\ n' = n + 1 /\ m' = m
Turn == m' = 1 - m /\ n' = n
Back == n = 4 /\ n' = 0 /\ m' = m
Next == Up \/ Turn \/ Back
Spec == Init /\ [][Next]_vars
Not == ~(/\ <>(n = 1 /\ m = 1) /\ <>(n = 2 /\ m = 0)
         /\ <>(n = 3 /\ m = 1) /\ <>(n = 4 /\ m = 0))
====
