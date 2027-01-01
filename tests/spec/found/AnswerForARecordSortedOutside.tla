---- MODULE AnswerForARecordSortedOutside ----
\* v is sorted by a comparison that never comes to its fields, and then not: D sorts the record in it both times.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p.y IN IF k = R THEN Len(SelectSeq(<<1, 2, 3>>, LAMBDA i : i < k.b)) + 1 ELSE 0
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E x \in {[a |-> 1, b |-> 2, c |-> 3]} : \E v \in {[y |-> x, w |-> 1]} : \E s \in {IF n < 4 THEN v = [y |-> 1] ELSE FALSE} : \E r \in {D(v)} : out' = <<r, s, IF n = 5 THEN <<3 \in DOMAIN v.y>> ELSE <<>>>>
====
