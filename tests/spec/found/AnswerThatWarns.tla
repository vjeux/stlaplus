---- MODULE AnswerThatWarns ----
\* TLC prints the very first warning twice, the second time without the line about -nowarning. D only warns from the fifth state on, when its answers are kept already, and it has to warn each time that it is worked out.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == [p EXCEPT !.b = 1, !.q = 1] IN Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k.b)) + k.a
Init == n = 0 /\ out = <<>>
Next == /\ n < 9 /\ n' = n + 1
        /\ \E x \in {IF n < 4 THEN [a |-> 1, b |-> 2, q |-> 0] ELSE [a |-> 1, b |-> 2, r |-> 0]} : out' = D(x)
====
