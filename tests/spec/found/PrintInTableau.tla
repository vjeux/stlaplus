---- MODULE PrintInTableau ----
\* A predicate in a node of the tableau prints. TLC evaluates it for all next states of a state, also for those that it knows already, and node by node.
EXTENDS Integers, TLC
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 0..2
Up == n < 3 /\ n' = n + 1 /\ m' = m
Turn == m' \in 0..2 /\ m' # m /\ n' = n
Back == n = 3 /\ n' = 0 /\ m' = m
Next == Up \/ Turn \/ Back
Spec == Init /\ [][Next]_vars /\ WF_vars(Up) /\ WF_vars(Back)
Again == (n = 1 /\ PrintT(<<"from", m>>)) ~> (n = 0 /\ PrintT(<<"to", m>>))
====
