---- MODULE LinkedInChainsFails12 ----
\* A part that is no truth value, or that can't be compared, in the middle of others: the text and the place of the error.
EXTENDS Integers, Sequences
VARIABLES n, out
R(i) == [a |-> i = 9, b |-> i # 9, v |-> IF i = 2 THEN 5 ELSE FALSE, k |-> IF i = 2 THEN 7 ELSE "x", s |-> <<i>>]
D(r, i) == CASE r.a -> 1 [] i = 0 \/ i = 1 -> 2 [] r.a /\ r.b -> 3
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = D(R(n), n)
====
