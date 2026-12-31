---- MODULE AskedLateFails6 ----
\* An argument that can't be worked out, and the body asks for it at last: the text and the place of the error.
EXTENDS Integers, Sequences
VARIABLES n, out
R(i) == [a |-> i, b |-> <<i>>, k |-> "x"]
Pick(i, a, b) == IF i < 3 THEN a ELSE IF i = 3 THEN b ELSE a
D(r, i) == Pick(i, [f |-> r.a], [f |-> r.b[3], g |-> r.k])
Init == n = 0 /\ out = 0
Next == n < 5 /\ n' = n + 1 /\ out' = D(R(n), n)
====
