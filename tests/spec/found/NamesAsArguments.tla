---- MODULE NamesAsArguments ----
\* Calls whose arguments are only names, in every order, of definitions that are too large to stand where they are called.
EXTENDS Integers, Sequences
VARIABLES n, out
One(x) == LET s == x * 2 IN <<s, x, \E i \in 1..2 : i = x>>
Two(x, y) == LET s == x - y IN <<s, y, x, \A i \in 1..2 : i # y>>
Three(x, y, z) == LET s == x - y IN <<s + z, z, y, x, \E i \in 1..3 : i + x = z>>
Four(x, y, z, w) == LET s == x - y IN <<s, w, z, y, x, {i \in 1..5 : i > w}>>
A(a, b) == <<One(a), One(b), Two(a, b), Two(b, a), Two(a, a), Two(b, b), Three(a, b, a), Three(b, a, b), Three(b, b, a), Three(a, a, b), Three(a, b, b), Three(b, a, a), Four(a, b, a, b), Four(b, a, b, a), Four(b, b, a, a)>>
B(r, q) == <<Two(r.a, q[1]), Two(q[1], r.a), Three(r.a, r.b, q[2]), Three(q[2], r.b, r.a), Three(q[1], 7, r.b), Three(7, q[1], q[2])>>
Init == n = 0 /\ out = <<>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<A(n, n + 4), A(5 - n, n), B([a |-> n, b |-> 9], <<n + 1, 2 * n>>)>>
====
