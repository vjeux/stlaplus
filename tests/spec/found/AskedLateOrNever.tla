---- MODULE AskedLateOrNever ----
\* Arguments that the body asks for later, twice, or never, and whose value is there already: fields, elements, numbers and truth values made of these, sequences and records of these. Those that TLC can't work out stand where nobody asks for them.
EXTENDS Integers, Sequences, TLC
VARIABLES n, r, s, out
Pick(i, a, b, c, d) == IF i = 0 THEN a ELSE IF i = 1 THEN b ELSE IF i = 2 THEN c ELSE d
Two(i, a, b) == IF i > 1 THEN <<a, b, a>> ELSE IF i = 1 THEN <<b, i>> ELSE <<i>>
Four(i, a, b, c) == CASE i = 0 -> <<a>> [] i = 1 -> <<b, a>> [] i = 2 -> <<c, b, a>> [] OTHER -> <<>>
R(i) == [a |-> i, b |-> <<i, i + 1>>, c |-> [d |-> "x", e |-> i % 2 = 0], k |-> IF i % 2 = 0 THEN "x" ELSE "y"]
Go(q, t, i) == LET z == i % 4 IN
  <<Pick(z, q.a, q.b, q.c.d, q.c), Pick(z, t[1], q.b[2], q.b[1] + t[2], Len(t) + q.a), Pick(z, q.a = i, q.k = "x", q.c.e /\ q.a > 1, ~q.c.e \/ q.k \in {"y"}), Pick(z, <<q.a, t[1]>>, [f |-> q.a, g |-> q.k], [k |-> q.k, a |-> q.b, m |-> t], <<>>),
    Two(z, q.c, q.b[2]), Two(z, q.a * 2, q.a - 1), Two(z, <<q.k>>, q.a <= z), Four(z, q.k, q.b, q.c.e),
    LET x == q.c.d y == q.b[1] + 1 v == <<q.a, q.k>> w == q.a > 2 IN IF z = 0 THEN <<v, x>> ELSE IF z = 1 THEN <<w, v>> ELSE IF z = 2 THEN <<y, y>> ELSE <<z>>>>
\* Nobody asks for what can't be worked out.
Never(q, t, i) == <<Pick(0, q.a, q.nothing, t[9], q.b.c), Pick(1, q.a["x"], q.k, q.b[7], q.a.b), Pick(2, q.a = "x", q.k = 1, i, q.k /\ TRUE), Pick(3, q.a + q.k, Len(q.a), <<q.nothing, 1>>, i), Two(0, [a |-> q.nothing], t["a"]), Four(3, q.c + 1, q.b > 1, ~q.a),
    LET x == q.nothing y == q.a = "x" v == <<t[7]>> IN IF i > 100 THEN <<x, y, v>> ELSE <<i>>>>
Init == n = 0 /\ r = R(0) /\ s = <<5, 6>> /\ out = <<>>
Next == n < 8 /\ n' = n + 1 /\ r' = R(n + 1) /\ s' = <<n, 2>> /\ out' = <<Go(r, s, n), Never(r, s, n), [r EXCEPT !.a = Pick(n % 4, @, @ + 1, r.a, 7), !.b = Two(n % 3, @, r.k), !.c.e = Pick(1, @ = 3, ~@, @, @)]>>
====
