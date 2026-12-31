---- MODULE AskedLateAndSorted ----
\* A record whose fields don't stand in their order, as an argument that the body asks for later: it is printed, compared, listed and put into a set, before and after somebody sorts it.
EXTENDS Integers, TLC
VARIABLES n, out
F(i, a, b) == IF i > 100 THEN 0 ELSE LET x == ToString(b) y == DOMAIN b IN <<x, y, ToString(b), b = a, {a, b}, b.z, b.c, [b EXCEPT !.c = @ + 1], ToString([k \in DOMAIN b |-> b[k]])>>
G(i, a) == IF i > 100 THEN 0 ELSE <<a = [z |-> i, b |-> i, c |-> i], a, a.c, DOMAIN a>>
R(i) == [q |-> i, p |-> <<i>>]
All(r, i) == <<F(i, [c |-> i, z |-> r.q, b |-> r.p], [z |-> r.q, b |-> r.p, c |-> i]), G(i, [z |-> i, c |-> r.q, b |-> r.q]), [z |-> i, c |-> r.q, b |-> r.q]>>
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = All(R(n), n + 0)
====
