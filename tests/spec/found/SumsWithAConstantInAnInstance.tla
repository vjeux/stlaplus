---- MODULE SumsWithAConstantInAnInstance ----
\* A constant with a value stands in a sum that is only a part of something else: f[x + C], x + C = y, x + C < y, r.f[x - C][C + 1]. Some states later, an instance puts something else in its place, in the same expressions.
EXTENDS SumsWithAConstant
VARIABLES v, n
I(k) == INSTANCE SumsWithAConstant WITH C <- k + 1
Init == n = 0 /\ v = [a |-> <<4, 5, 6, 7, 8, 9>>, b |-> <<<<1, 2, 3, 4>>, <<4, 5, 6, 7>>, <<7, 8, 9, 10>>, <<10, 11, 12, 13>>>>, c |-> 2, d |-> <<>>]
Next == n < 9 /\ n' = n + 1 /\ v' = [v EXCEPT !.c = (n % 3) + 1, !.d = IF n < 4 THEN All(v) ELSE IF n % 2 = 0 THEN I(n % 3)!All(v) ELSE <<All(v), I(n % 3)!All(v), I(1)!All(v)>>]
====
