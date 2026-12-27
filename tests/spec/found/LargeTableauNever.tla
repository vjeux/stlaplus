---- MODULE LargeTableauNever ----
\* A tableau with more than 64 nodes. Nothing leads back, so a behavior stays with some n for ever, and there it never keeps one of the promises. So the components of the states are enough to know that there is no counterexample, without all pairs of a state and a node.
\* count: components: enough for all
\* count: checked at the end, with a store
EXTENDS Integers
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 0..1
Up == n < 3 /\ n' = n + 1 /\ m' = m
Turn == m' = 1 - m /\ n' = n
Next == Up \/ Turn
Spec == Init /\ [][Next]_vars
Not == ~(/\ (n = 0 ~> n = 1) /\ (n = 1 ~> n = 2)
         /\ (n = 2 ~> n = 3) /\ (n = 3 ~> n = 0))
====
