---- MODULE EndWithGraph ----
\* The run ends with an invariant. TLC still puts the last state into its behavior graph. Nothing comes of it, so nobody needs all of the graph.
EXTENDS Naturals
VARIABLES x, y
vars == <<x, y>>
Init == x = 0 /\ y \in 0..2
Next == \/ x < 30 /\ x' = x + 1 /\ y' = y
        \/ y < 30 /\ y' = y + 1 /\ x' = x
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Inv == x + y < 25
Live == <>(x = 30 \/ y = 30)
====
