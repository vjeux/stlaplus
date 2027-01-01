---- MODULE QuietForToString ----
\* ToString makes a string and does nothing else.
EXTENDS Integers, Sequences, FiniteSets, TLC
Text(k) == IF k > 0 /\ k < 9 THEN ToString({i \in 1..3 : i # k}) ELSE ""
Says(k) == PrintT(k)
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Text(1), Text(1), Q(4), Q(4), Says(n)>>
====
