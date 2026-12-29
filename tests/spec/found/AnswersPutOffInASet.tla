---- MODULE AnswersPutOffInASet ----
\* The same inside of a set or a sequence.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n, m) == IF n > 0 THEN Cardinality({i \in 0..n : \E j \in 0..1 : i > j}) ELSE m
S(e) == Print(<<"arg", e>>, e)
H(p, q) == <<F(p, {q, 1}), F(p, {q} \cup {1}), F(p, <<q>>)>>
Asked(z) == IF z > 90 THEN <<>> ELSE <<H(1, S(3)), H(0, S(4)), H(1, S(3))>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
