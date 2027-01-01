---- MODULE QuietWithAnOperator ----
\* Twice hands an operator on, and that one prints. So Uses prints, although neither its text nor that of Twice has a Print in it.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF PrintT(<<"says", k>>) THEN k + 1 ELSE 0
Twice(F(_), k) == F(k) + F(k + 1)
Uses(k) == IF k > 0 /\ k < 9 THEN Twice(Says, k) + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Uses(1), Uses(1), Q(4), Q(4)>>
====
