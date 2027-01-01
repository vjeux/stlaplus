---- MODULE LoopReadsThePlaceOfAnExcept ----
\* The filter reads s.n only in the place that the EXCEPT changes. Nothing else that it reads is another one in the next state.
EXTENDS Integers, Sequences
VARIABLES s, out
One == [j \in 0..3 |-> 0]
D(r) == {i \in 0..3 : [One EXCEPT ![r.n] = 1][i] = 1}
Deep(r) == {i \in 0..3 : [[a |-> One, b |-> 0] EXCEPT !.a[r.n] = 1].a[i] = 1}
Init == s = [n |-> 0, k |-> 7] /\ out = <<>>
Next == s' = [s EXCEPT !.n = (@ + 1) % 4] /\ \E one \in {s} : out' = <<D(one), Deep(one), D(one)>>
====
