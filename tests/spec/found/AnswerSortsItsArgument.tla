---- MODULE AnswerSortsItsArgument ----
\* D compares its argument, which sorts it. If D's answer is there already, the new argument has to count as sorted all the same: 3 \in DOMAIN x compares with "b" first then, and not with "a".
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p IN IF k = R THEN Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k.b)) + 1 ELSE 0
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E x \in {[a |-> 1, b |-> 2, c |-> 3]} : \E r \in {D(x)} : out' = <<r, IF n = 5 THEN <<3 \in DOMAIN x>> ELSE <<>>>>
====
