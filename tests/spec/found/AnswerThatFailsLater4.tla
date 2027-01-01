---- MODULE AnswerThatFailsLater4 ----
\* The state itself can't be fingerprinted, because a set in the answer's record has members of two kinds.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == [a |-> p, b |-> Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < p)), c |-> "x"]
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(1)} : out' = IF n = 5 THEN {r, [a |-> 1, b |-> 0, c |-> 7]} ELSE {r}
====
