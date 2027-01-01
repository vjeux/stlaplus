---- MODULE AnswerForNamesInAnotherOrder ----
\* The names of a record are moved when somebody sorts it. The first argument was written as [b |-> 1, a |-> 1] when D asked for its text, and the next one is written as [a |-> 1, b |-> 1].
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
A == [a |-> 1, b |-> 1]
D(p) == LET k == ToString(p) IN IF k = "" THEN "none" ELSE k
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E v \in {IF n < 3 THEN [b |-> 1, a |-> 1] ELSE [a |-> 1, b |-> 1]} : \E r \in {D(v)} : \E s \in {v = A} : out' = <<r, s>>
====
