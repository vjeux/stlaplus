---- MODULE AnswerForOneRecordTwice ----
\* D sorts its first argument and gives back a copy of the second one. If both are the same record, the copy counts as sorted, too, and else not.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p, q) == LET k == p IN IF k = R THEN [q EXCEPT !.a = Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k.b)) + 5] ELSE q
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E x \in {[a |-> 1, b |-> 2, c |-> 3]} : \E z \in {[a |-> 1, b |-> 2, c |-> 3]} : \E r \in {IF n < 4 THEN D(x, z) ELSE D(x, x)} : out' = <<r.a, IF n = 5 THEN <<3 \in DOMAIN r>> ELSE <<>>>>
====
