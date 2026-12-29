---- MODULE AnswersFromTheState ----
\* The same argument in another state: the definition reads a variable.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
F(n) == Cardinality({i \in 0..n : \E j \in 0..1 : i + j > x})
G(n) == F(n) + F(n) + y
Asked(z) == IF z > 90 THEN <<>> ELSE <<F(2), G(2), F(2)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
