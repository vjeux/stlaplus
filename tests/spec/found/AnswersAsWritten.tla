---- MODULE AnswersAsWritten ----
\* Values that are equal and were written in another way, in a text.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
F(s) == ToString(<<s, \A i \in 0..1 : \E j \in 0..1 : j >= i>>)
P(n) == [i \in 1..n |-> i]
Asked(z) == IF z > 90 THEN <<>> ELSE <<F({1, 2, 3}), F(1..3), F({3, 2, 1}), F({1, 1, 2, 3}), F(<<1, 2>>), F(P(2)), F([i \in 1..2 |-> i]), F(<<>>), F(P(0)), F([i \in {} |-> 1]), F([a |-> 1, b |-> 2]), F([b |-> 2, a |-> 1]), F([s \in {"a", "b"} |-> IF s = "a" THEN 1 ELSE 2])>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
