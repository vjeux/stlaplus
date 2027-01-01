---- MODULE AnswerThatIsTheArgument ----
\* D gives back its argument itself: whoever sorts the answer sorts the argument.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == IF Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < p.b)) = 1 THEN p ELSE [p EXCEPT !.a = 7]
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E x \in {[a |-> 1, b |-> 2, c |-> 3]} : \E r \in {D(x)} : \E s \in {r = R} : out' = <<r.a, s, IF n = 5 THEN <<3 \in DOMAIN x>> ELSE <<>>>>
====
