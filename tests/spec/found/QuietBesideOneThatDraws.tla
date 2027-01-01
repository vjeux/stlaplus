---- MODULE QuietBesideOneThatDraws ----
\* Draws takes another number each time. Q may keep its answers, Draws may not.
EXTENDS Integers, Sequences, FiniteSets, TLC
Draws(k) == IF k > 0 /\ k < 9 THEN RandomElement(1..1000000) + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Draws(1), Draws(1), Draws(1), Q(4), Q(4)>>
====
