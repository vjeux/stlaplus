---- MODULE QuietWithEnabled ----
\* There is an ENABLED, too: only there something is worked out once more than it seems. Says prints each time.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF k > 0 /\ k < 9 /\ PrintT(<<"asked", k>>) THEN {i \in 1..3 : i # k} ELSE {}
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Step == n < 3 /\ n' = n + 1 /\ out' = Says(1)
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Says(1), Q(4), Q(4), ENABLED Step, ENABLED Step>>
====
