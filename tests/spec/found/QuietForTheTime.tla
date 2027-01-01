---- MODULE QuietForTheTime ----
\* JavaTime is another number later.
EXTENDS Integers, Sequences, FiniteSets, TLC
Later(k) == IF k > 0 /\ k < 9 THEN JavaTime > 0 /\ k > 0 ELSE FALSE
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Later(1), Later(1), Q(4), Q(4)>>
====
