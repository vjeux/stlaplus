---- MODULE AnswerThatFailsLater1 ----
\* What D gives can't be compared with a record of numbers. The error names the places of the values that TLC was in the middle of: a new record from an answer that was kept has the place where it was made.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == [a |-> p, b |-> Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < p)), c |-> "x"]
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(1)} : out' = <<r.a, IF n = 5 THEN r = R ELSE FALSE>>
====
