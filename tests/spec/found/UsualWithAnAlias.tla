---- MODULE UsualWithAnAlias ----
\* The ALIAS is worked out for each state of the trace, and asks for answers, too.
EXTENDS Integers, Sequences, FiniteSets
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Q(4), Q(4)>>
Inv == n < 4
Alias == [n |-> n, q |-> Q(4), again |-> Q(4)]
====
