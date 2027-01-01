---- MODULE QuietForTheLevel ----
\* Level asks how far the search is.
EXTENDS Integers, Sequences, FiniteSets, TLC
Level(k) == IF k > 0 /\ k < 9 THEN TLCGet("level") + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Level(1), Level(1), Q(4), Q(4)>>
====
