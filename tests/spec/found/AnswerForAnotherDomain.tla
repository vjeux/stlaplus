---- MODULE AnswerForAnotherDomain ----
\* The same with {1, 3} and {1, 4}.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(f) == LET k == DOMAIN f IN IF 3 \in k THEN Cardinality(k) + 5 ELSE Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < 2)) + 3
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E f \in {IF n % 2 = 0 THEN [i \in {3, 1} |-> 5] ELSE [i \in {4, 1} |-> 5]} : out' = D(f)
====
