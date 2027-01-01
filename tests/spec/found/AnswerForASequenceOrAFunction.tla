---- MODULE AnswerForASequenceOrAFunction ----
\* <<5, 5>> and [i \in 1..2 |-> 5] are equal, but an error names one of them a tuple and the other one a function.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(f) == LET k == f IN IF Len(k) = Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < 1)) THEN <<1>> ELSE k
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E f \in {IF n < 5 THEN <<5, 5>> ELSE [i \in 1..2 |-> 5]} : \E r \in {D(f)} : out' = <<r, IF n = 5 THEN r[7] ELSE 0>>
====
