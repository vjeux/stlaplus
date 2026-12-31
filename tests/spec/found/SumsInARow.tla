---- MODULE SumsInARow ----
\* Several operators whose second part is a number, around a name, a field, an entry or a call: the middle is looked up or worked out, and if it is no number, TLC says so.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
Id(x) == x
A(x, r, q) == <<((x - 1) % 3) + 1, (((r.a * 2) - 3) \div 2) + 5, ((q[1] + 1) * 2) - 4, ((Len(q) + 2) % 3) - 7, ((Id(x) + 3) * 5) % 7, ((x + 2147483000) - 2147483000) + 1, (-(x + 1)) + 3>>
B(x) == ((x + 1) * 2) - 3
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = <<A(n, [a |-> n + 2], <<n, n>>), PrintT(n), B(IF n < 3 THEN n ELSE "x")>>
====
