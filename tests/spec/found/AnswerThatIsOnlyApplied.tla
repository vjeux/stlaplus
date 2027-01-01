---- MODULE AnswerThatIsOnlyApplied ----
\* If D(one) is only applied, TLC doesn't list the function, and the text of the error calls it a function. The answer that was kept before is a sequence.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p IN [j \in 1..2 |-> k + j + Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k))]
U(p, m) == IF m < 5 THEN D(p) ELSE <<D(p)[m + 2]>>
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E one \in {1} : out' = U(one, n)
====
