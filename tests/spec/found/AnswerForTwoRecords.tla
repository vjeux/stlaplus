---- MODULE AnswerForTwoRecords ----
\* The other way round: the first time, both are the same record.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p, q) == LET k == p IN IF k = R THEN [q EXCEPT !.a = Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k.b)) + 5] ELSE q
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E x \in {[a |-> 1, b |-> 2, c |-> 3]} : \E z \in {[a |-> 1, b |-> 2, c |-> 3]} : \E r \in {IF n < 4 THEN D(x, x) ELSE D(x, z)} : out' = <<r.a, IF n = 5 THEN <<3 \in DOMAIN z>> ELSE <<>>>>
====
