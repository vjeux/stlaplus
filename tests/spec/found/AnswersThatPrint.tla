---- MODULE AnswersThatPrint ----
\* A definition that prints is worked out each time.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
F(n) == \A i \in 0..n : \E j \in 0..1 : PrintT(<<n, i, j>>)
G(n) == F(n) /\ F(n)
Asked(z) == IF z > 90 THEN <<>> ELSE <<F(1), F(1), G(z)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
