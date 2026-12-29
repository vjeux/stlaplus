---- MODULE AnswersNotAskedFor ----
\* The same with functions that are applied outside of their domain.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
F(n, m) == IF n > 0 THEN Cardinality({i \in 0..n : \E j \in 0..1 : i > j}) ELSE m
S(e) == Print(<<"arg", e>>, e)
E == <<>>
Asked(z) == IF z > 90 THEN <<>> ELSE <<F(2, Head(E)), F(2, E[1]), F(2, S(7)), F(0, S(8)), F(2, 1 \div 0), F(z + 1, Head(E))>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
