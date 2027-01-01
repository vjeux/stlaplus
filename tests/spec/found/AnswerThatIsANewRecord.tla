---- MODULE AnswerThatIsANewRecord ----
\* D makes a new record each time: whoever sorts it doesn't sort the next one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == [a |-> p, b |-> Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < p)), c |-> 3]
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(1)} : \E s \in {IF n < 4 THEN r = R ELSE FALSE} : out' = <<r.a, s, IF n = 5 THEN <<3 \in DOMAIN r>> ELSE <<>>>>
====
