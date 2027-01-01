---- MODULE AnswerWithAVariable ----
\* D reads a variable through another definition.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
E(p) == p + n
D(p) == LET k == p IN E(k) + Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k))
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E one \in {1} : out' = D(one)
====
