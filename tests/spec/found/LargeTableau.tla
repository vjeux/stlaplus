---- MODULE LargeTableau ----
\* A tableau with 90 nodes, and no counterexample. The states of the circle and their steps have all that one needs, but no behavior goes through them like that.
\* count: components: not enough
\* count: checked at the end, with a store
EXTENDS Integers
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 0..1
Up == n < 4 /\ n' = n + 1 /\ m' = m
Turn == m' = 1 - m /\ n' = n
Back == n = 4 /\ n' = 0 /\ m' = m
Next == Up \/ Turn \/ Back
Spec == Init /\ [][Next]_vars /\ WF_vars(Up) /\ WF_vars(Back)
Turns == (n = 0 ~> n = 1) /\ (n = 1 ~> n = 2)
Not == ~(Turns /\ [](n = 4 => [](n = 4)) /\ <>(m = 1))
====
