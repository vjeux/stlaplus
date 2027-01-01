---- MODULE HeardWhileAConstantIsWorkedOut ----
\* E gets its value at the start, and asks D twice for the same. C has no value then yet: it comes later. So D(1) prints twice while E is worked out, and C counts.
EXTENDS Integers, Sequences, FiniteSets, TLC
C == Print("c", 2)
D(k) == C + Cardinality({i \in 1..5 : i # k})
E == <<D(1), D(1), D(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<E, D(1), D(1)>>
====
