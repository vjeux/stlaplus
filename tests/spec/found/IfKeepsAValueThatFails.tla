---- MODULE IfKeepsAValueThatFails ----
\* One way through an IF gives a function that TLC keeps as it was written, and one of its values fails. TLC only works out those that somebody asks for, and only fails when it is that one.
EXTENDS Naturals, Sequences
VARIABLES f, n
S == 1..3
Init == f = [i \in S |-> 0] /\ n = 0
Part(g, k) == [i \in S |-> IF i = 3 /\ k = 2 THEN Head(<<>>) ELSE g[i] + k]
Pair(g, k) == IF k = 0 THEN [a |-> g, b |-> k] ELSE [a |-> Part(g, k), b |-> k]
Go(k) == LET p == Pair(f, k) IN n < 6 /\ p.a[1] + p.a[2] < 9 /\ n' = n + p.a[1] /\ f' = [f EXCEPT ![1] = p.a[2] % 4]
Last == n = 5 /\ LET p == Pair(f, 2) IN n' = p.a[3] /\ UNCHANGED f
Next == \E k \in 0..2 : Go(k) \/ Last
Small == n < 40
====
