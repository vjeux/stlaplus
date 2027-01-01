---- MODULE AnswerForNamesThatWereMoved ----
\* The other way round: v is written as [b |-> 2, a |-> 1, c |-> 3], and in the first states somebody sorts it before D gets it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p IN IF Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k.b)) = 1 THEN [k EXCEPT !.a = 1] ELSE k
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E v \in {[b |-> 2, a |-> 1, c |-> 3]} : \E s \in {IF n < 4 THEN v = [a |-> 1] ELSE FALSE} : \E r \in {D(v)} : out' = <<r.a, IF n = 5 THEN <<3 \in DOMAIN r>> ELSE <<>>>>
====
