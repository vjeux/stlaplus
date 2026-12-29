---- MODULE AnswersForAnInterval ----
\* An interval and the set of its members are equal, and ToString writes them in another way.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(s) == ToString(<<(\A i \in 0..1 : \E j \in 0..1 : j >= i), s>>)
S(s) == IF s = 1..3 THEN F(s) ELSE ""
Asked(z) == IF z > 90 THEN <<>> ELSE <<S(1..3), S({3, 1, 2}), S(1..3), F(1..3), S({1, 2, 3}), IF z = 2 THEN S({2, 3, 1}) ELSE 0>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
