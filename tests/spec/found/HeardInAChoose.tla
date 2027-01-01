---- MODULE HeardInAChoose ----
\* CHOOSE draws: its condition is worked out again each time.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN CHOOSE i \in 1..5 : i > k /\ PrintT(<<"choose", i>>) ELSE 0
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2)>>
====
