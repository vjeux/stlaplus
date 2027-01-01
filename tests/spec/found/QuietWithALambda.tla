---- MODULE QuietWithALambda ----
\* The LAMBDA that Uses hands on prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
Twice(F(_), k) == F(k) + F(k + 1)
Uses(k) == IF k > 0 /\ k < 9 THEN Twice(LAMBDA i : IF PrintT(<<"lambda", i>>) THEN i ELSE 0, k) + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Uses(1), Uses(1), Q(4), Q(4)>>
====
