---- MODULE AnswerForAnotherInterval ----
\* Two functions with the same values and other arguments: 1..2 and 2..3.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(f) == LET k == DOMAIN f IN IF 1 \in k THEN Cardinality(k) + 5 ELSE Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < 2)) + 3
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E f \in {IF n % 2 = 0 THEN [i \in 1..2 |-> 5] ELSE [i \in 2..3 |-> 5]} : out' = D(f)
====
