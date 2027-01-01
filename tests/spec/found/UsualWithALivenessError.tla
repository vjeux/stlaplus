---- MODULE UsualWithALivenessError ----
\* The trace has a loop, and there are WF and ENABLED.
EXTENDS Integers, Sequences, FiniteSets
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == \/ n < 6 /\ n' = n + 1 /\ out' = <<Q(4), Q(4)>>
        \/ n = 6 /\ n' = 3 /\ out' = <<Q(9)>>
Spec == Init /\ [][Next]_<<n, out>> /\ WF_<<n, out>>(Next)
Live == <>[](n = 6)
====
