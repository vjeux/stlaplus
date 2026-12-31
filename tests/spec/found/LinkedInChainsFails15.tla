---- MODULE LinkedInChainsFails15 ----
\* A part that is no truth value, or that can't be compared, in the middle of others: the text and the place of the error.
EXTENDS Integers, Sequences
VARIABLES n, out
R(i) == [a |-> i = 9, b |-> i # 9, v |-> IF i = 2 THEN 5 ELSE FALSE, k |-> IF i = 2 THEN 7 ELSE "x", s |-> <<i>>]
D(r, i) == LET g == [j \in 0..2 |-> j] IN IF Len(g) = 3 \/ r.a THEN 1 ELSE 0
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = D(R(n), n)
====
