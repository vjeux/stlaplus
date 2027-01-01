---- MODULE AnswerForASetInItsOrder ----
\* The members stand in order already, but only a set that somebody has sorted is asked by halves: "a" \in s compares with 2 first then, and not with 1.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(s) == LET k == s IN IF k = {1, 2, 3} THEN Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < 2)) + 1 ELSE 0
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E s \in {{1, 2, 3}} : \E r \in {D(s)} : out' = <<r, IF n = 5 THEN <<"a" \in s>> ELSE <<>>>>
====
