---- MODULE HeardWithFairness ----
\* With WF and ENABLED, arguments are worked out again there. Says prints each time.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF PrintT(<<"says", k>>) THEN k + 1 ELSE 0
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in 1..9 : i # k} ELSE {}
VARIABLES n, out
vars == <<n, out>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<D(1), D(1), Says(1)>>
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Live == <>(n = 4)
====
