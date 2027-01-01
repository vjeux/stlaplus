---- MODULE AnswerForOtherNames ----
\* Two records with the same values and other names.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == DOMAIN p IN IF "a" \in k THEN 1 ELSE Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < 2)) + 3
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E v \in {IF n % 2 = 0 THEN [a |-> 1, b |-> 2] ELSE [c |-> 1, d |-> 2]} : \E s \in {IF v = R THEN 1 ELSE 0} : out' = <<D(v), s>>
====
