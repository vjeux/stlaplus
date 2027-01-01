---- MODULE AnswerThatFailsLater3 ----
\* The same for a sequence and for a set with members of two kinds.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p IN <<k, "x", Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < p))>>
E(p) == LET k == p IN {<<k, "x", Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < p))>>}
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(1)} : \E s \in {E(1)} : out' = <<r, s, IF n = 5 THEN s = {<<1, 2, 3>>} ELSE IF n = 6 THEN r = <<1, 2, 3>> ELSE FALSE>>
====
