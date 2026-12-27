---- MODULE PrintInFirstState ----
\* A predicate in a node of the tableau prints, and fails for the last initial state. What it has printed for the others must not come twice.
EXTENDS Integers, TLC
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 1..3
Next == n < 3 /\ n' = n + 1 /\ m' = m
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Again == (PrintT(<<"from", n, m>>) /\ <<1, 2>>[m] > 0) ~> (n = 3)
====
