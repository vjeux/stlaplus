---- MODULE LateManyNextStatesBad ----
\* not through the disk
\* A state with very many next states comes late, when code does the search and writes down the behavior graph. The lists for next states grow then, and the graph needs room for all of these states and for what is said about their nodes.
EXTENDS Naturals
VARIABLE x
Init == x = 0
Next == \/ x < 300 /\ x' = x + 1
        \/ x = 300 /\ x' \in 1000..100000
        \/ x > 300 /\ x' = x
Spec == Init /\ [][Next]_x /\ WF_x(Next)
P == (x = 70000) ~> (x = 0)
====
