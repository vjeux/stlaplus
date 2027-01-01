---- MODULE UsualWithoutAnError ----
\* Nothing in here prints. Q keeps its answers, also without -noTE.
EXTENDS Integers, Sequences, FiniteSets
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Q(4), Q(4), Q(9)>>
====
