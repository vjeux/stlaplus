---- MODULE AnswersFromTheStateBelow ----
\* The same, where another definition reads it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
Low == {i \in 0..3 : \E j \in 0..1 : i + j > x}
F(n) == Cardinality({i \in Low : \E j \in 0..1 : i + j > n})
Asked(z) == IF z > 90 THEN <<>> ELSE <<F(1), F(1)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
