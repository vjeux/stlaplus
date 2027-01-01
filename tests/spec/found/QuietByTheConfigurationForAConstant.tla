---- MODULE QuietByTheConfigurationForAConstant ----
\* The configuration puts Op in place of C. Op has a value of its own, but TLC works it out again each time that somebody asks for C, and it prints then.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT C
Op == IF PrintT("Op") THEN 3 ELSE 0
Uses(k) == IF k > 0 /\ k < 9 THEN C + C + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Uses(1), Uses(1), Q(4), Q(4)>>
====
