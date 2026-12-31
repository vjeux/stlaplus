---- MODULE NamesInACondition ----
\* x = y, x < y, x \in {...} and f[x] = y for names, fields and numbers on both sides: in all combinations, and each one several times with other values.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
P(x, y, r, q) == <<x = y, y = x, x # y, x < y, y < x, x = 1, y = 1, r.a = y, y = r.a, r.a < x, q[1] = y, q[1] = r.a, x \in DOMAIN q, y \in DOMAIN q, x + 1 = y, y = x + 1, x + 1 < y - 1, r.c = "s", r.c # r.d, q = <<>>, q[2] = q[1], q[x] = q[y], q[x] < y>>
Q(x, y, r) == <<IF x = y THEN 1 ELSE 2, IF r.a = y /\ x < y THEN 3 ELSE 4, IF x = 1 \/ y = 1 THEN r.a ELSE x, IF ~(x = r.a) => y > 0 THEN y ELSE 0>>
Init == n = 0 /\ out = <<>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<P(n + 1, 3 - n, [a |-> n + 1, c |-> "s", d |-> IF n = 1 THEN "s" ELSE "t"], <<n + 1, 2, 1>>), Q(n, 2 - n, [a |-> 1])>>
====
