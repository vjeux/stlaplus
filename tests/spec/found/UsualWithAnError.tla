---- MODULE UsualWithAnError ----
\* The invariant is violated in the fifth state: then TLC writes the trace, with definitions that print and count. Q keeps its answers until then.
EXTENDS Integers, Sequences, FiniteSets
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Q(4), Q(4), Q(n)>>
Inv == n < 4
====
