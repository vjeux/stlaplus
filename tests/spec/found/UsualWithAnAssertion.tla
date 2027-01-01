---- MODULE UsualWithAnAssertion ----
\* Assert fails in the middle of Next. The trace comes behind it.
EXTENDS Integers, Sequences, FiniteSets, TLC
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1 /\ Assert(n < 4, "too far")
        /\ out' = <<Q(4), Q(4)>>
====
