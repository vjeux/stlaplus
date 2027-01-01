---- MODULE QuietWithAnOperatorOfALet ----
\* The operator of the LET prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
Uses(k) == LET Says(i) == IF PrintT(<<"let", i>>) THEN i + 1 ELSE 0 IN IF k > 0 /\ k < 9 THEN Says(k) + Says(k) + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Uses(1), Uses(1), Q(4), Q(4)>>
====
