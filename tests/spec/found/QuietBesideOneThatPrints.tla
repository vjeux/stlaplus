---- MODULE QuietBesideOneThatPrints ----
\* Says prints each time that somebody asks for it. Q may keep its answers, Says may not.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF k > 0 /\ k < 9 /\ PrintT(<<"asked", k>>) THEN {i \in 1..3 : i # k} ELSE {}
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Says(1), Says(1), Q(4), Q(4)>>
====
