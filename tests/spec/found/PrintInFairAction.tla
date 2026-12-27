---- MODULE PrintInFairAction ----
\* TLC evaluates ENABLED Up and Up for the fairness, for each next state of each state, and in the order of its set of next states. So the lines come again and again.
EXTENDS Integers, TLC
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 0..2
Up == n < 3 /\ n' = n + 1 /\ PrintT(<<"up", n, m>>) /\ m' = m
Turn == m' \in 0..2 /\ m' # m /\ n' = n
Back == n = 3 /\ n' = 0 /\ m' = m
Next == Up \/ Turn \/ Back
Spec == Init /\ [][Next]_vars /\ WF_vars(Up) /\ WF_vars(Back)
Again == []<>(n = 0)
====
