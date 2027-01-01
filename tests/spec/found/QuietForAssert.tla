---- MODULE QuietForAssert ----
\* Assert fails in the fourth state, and prints nothing before.
EXTENDS Integers, Sequences, FiniteSets, TLC
Sure(k) == IF k > 0 /\ k < 9 /\ Assert(k < 4, <<"too large", k>>) THEN {i \in 1..3 : i # k} ELSE {}
Says(k) == PrintT(k)
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Sure(1), Sure(1), Sure(n + 1), Q(4), Q(4), Says(n)>>
====
