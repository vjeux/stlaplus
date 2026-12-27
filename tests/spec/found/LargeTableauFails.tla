---- MODULE LargeTableauFails ----
\* A tableau with 117 nodes, and a counterexample.
EXTENDS Integers
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 0..1
Up == n < 4 /\ n' = n + 1 /\ m' = m
Turn == m' = 1 - m /\ n' = n
Back == n = 4 /\ n' = 0 /\ m' = m
Next == Up \/ Turn \/ Back
Spec == Init /\ [][Next]_vars /\ WF_vars(Up)
Turns == (n = 0 ~> n = 1) /\ (n = 1 ~> n = 2)
Not == ~(Turns /\ <>(n = 4 /\ m = 1) /\ <>(m = 0))
====
