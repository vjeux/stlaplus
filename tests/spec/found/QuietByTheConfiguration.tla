---- MODULE QuietByTheConfiguration ----
\* The configuration puts an operator that prints in place of a constant one.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT Op(_)
Says(k) == IF PrintT(<<"for Op", k>>) THEN k + 1 ELSE 0
Uses(k) == IF k > 0 /\ k < 9 THEN Op(k) + Op(k) + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Uses(1), Uses(1), Q(4), Q(4)>>
====
