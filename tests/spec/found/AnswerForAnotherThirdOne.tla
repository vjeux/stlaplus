---- MODULE AnswerForAnotherThirdOne ----
\* And the third argument.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p, q, s) == LET k == p + 2 * q IN IF k > 0 THEN k * 3 + s ELSE 0
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E one \in {1} : \E t \in {n % 2} : out' = D(one, one, t)
====
