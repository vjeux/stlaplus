---- MODULE AnswerForALongerSequence ----
\* <<5>> and <<5, 5>>.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(f) == LET k == f IN IF Len(k) = 1 THEN Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < 2)) + 5 ELSE Len(k)
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E f \in {IF n % 2 = 0 THEN <<5>> ELSE <<5, 5>>} : out' = D(f)
====
