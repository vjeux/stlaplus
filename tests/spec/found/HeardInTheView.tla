---- MODULE HeardInTheView ----
\* The VIEW and the CONSTRAINT ask definitions that print.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Says(k) == IF PrintT(<<"view", k>>) THEN k ELSE 0
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in 1..9 : i # k} ELSE {}
V == <<n, D(1)>>
C == Says(1) = Says(1) /\ D(1) = D(1)
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1)>>
====
