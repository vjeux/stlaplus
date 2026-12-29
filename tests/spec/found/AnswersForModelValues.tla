---- MODULE AnswersForModelValues ----
\* Model values, and strings with the same text.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
CONSTANTS p, q, S
F(e) == {i \in S : \E j \in {p, q} : i = j \/ i = e}
G(e) == ToString(<<e, \A i \in 0..1 : \E j \in 0..1 : i = j>>)
Asked(z) == IF z > 90 THEN <<>> ELSE <<F(p), F(q), F(p), G(p), G(q), G("p"), G(S)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
