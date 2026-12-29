---- MODULE AnswersPutOff ----
\* Arguments that print or fail, and that nobody asks for, or that are asked for later.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n, m) == IF n > 0 THEN Cardinality({i \in 0..n : \E j \in 0..1 : i > j}) ELSE m
S(e) == Print(<<"arg", e>>, e)
H(p, q) == F(p, q + 1) + F(p, q)
G(p, q) == F(p, q) + F(p, q + 1)
Asked(z) == IF z > 90 THEN <<>> ELSE <<H(1, S(3)), H(0, S(4)), G(1, S(5)), G(0, S(6)), LET u == S(7) IN F(1, u + 1) + F(1, u), LET v == S(8) IN F(0, v * 2) + F(0, v), H(1, Head(<<>>)), G(2, 1 \div 0)>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
