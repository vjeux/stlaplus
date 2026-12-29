---- MODULE AnswersForAFunction ----
\* A sequence and a function over 1..2 are equal, and fail with other texts.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(s) == [s EXCEPT ![1] = IF (\A i \in 0..1 : \E j \in 0..1 : j >= i) THEN 5 ELSE 6]
P(n) == [i \in 1..n |-> i]
S(s, n) == IF s = <<1, 2>> THEN LET q == F(s) IN <<q, IF n > 0 THEN q[n] ELSE 0>> ELSE 0
Asked(z) == IF z > 90 THEN <<>> ELSE <<S(<<1, 2>>, 0), S(P(2), 0), S(<<1, 2>>, 2), IF z = 1 THEN S(P(2), 3) ELSE 0>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
