---- MODULE AnswerThatFailsLater2 ----
\* The same for a record that somebody has sorted before.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == [a |-> p, b |-> Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < p)), c |-> "x"]
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(1)} : \E s \in {r = [a |-> 1]} : out' = <<r.a, s, IF n = 5 THEN R = r ELSE FALSE>>
====
