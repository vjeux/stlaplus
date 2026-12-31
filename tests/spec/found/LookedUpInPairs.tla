---- MODULE LookedUpInPairs ----
\* The same for the argument of a definition: lists of lists with two different places, and comparisons that are FALSE for = and TRUE for #, of numbers, strings, model values, fields, elements and sums. In the last states some of the places aren't there, or something is no number.
EXTENDS Integers, Sequences
CONSTANTS M, O
VARIABLES n, r, out
Init == n = 0 /\ out = <<>> /\ r = [a |-> [b |-> [c |-> 3, d |-> "x"], e |-> <<<<1, 2, 3>>, <<4, 5, 6>>, <<7, 8, 9>>>>], m |-> M, i |-> 1, j |-> 2, f |-> [x \in 0..3 |-> [y \in 1..3 |-> 10 * x + y]]]
Two(f, x, y) == f[x][y]
Look(q) == <<q.a.e[q.i][q.j], q.a.e[q.j][q.i], q.a.e[q.i + 1][3 - q.j], q.a.e[(q.i % 3) + 1][3], q.f[q.i - 1][q.j], q.f[q.j][q.i], Two(q.a.e, q.i, q.j), Two(q.f, q.j, q.i)>>
Same(q) == <<q.i = q.j, q.i # q.j, q.a.b.c = 3, q.a.b.c # 3, q.a.b.c = q.i + 2, q.a.b.c # q.i + 2, q.a.b.d = "x", q.a.b.d # "x", q.a.b.d = "y", q.a.b.d # "y", q.m = M, q.m # M, q.m = O, q.m # O, q.a.e[q.i][q.j] = q.a.e[q.j][q.i], q.a.e[q.i][q.j] # q.a.e[q.j][q.i], q.i + 1 = q.j, q.i + 1 # q.j, q.i * 2 < q.j + 1, q.i >= q.a.b.c, q.a.e[q.i][1] > q.j, 5 # q.i, q.f[1][1] # 11, q.f[1][1] = 11>>
Next == n < 14 /\ n' = n + 1 /\ out' = <<Look(r), Same(r)>> /\ r' = [r EXCEPT !.i = IF n = 12 THEN 4 ELSE (n % 2) + 1, !.j = ((n \div 2) % 2) + 1, !.a.b.c = n % 4, !.a.b.d = IF n % 2 = 0 THEN "x" ELSE "y", !.m = IF n % 3 = 0 THEN O ELSE M]
====
