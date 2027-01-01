---- MODULE QuietWithARecursiveOne ----
\* Down calls itself and prints only at the end.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE Down(_)
Down(k) == IF k = 0 THEN IF PrintT("down") THEN 0 ELSE 1 ELSE 1 + Down(k - 1)
Uses(k) == IF k > 0 /\ k < 9 THEN Down(k) + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Uses(3), Uses(3), Down(2), Down(2), Q(4), Q(4)>>
====
