---- MODULE RecursionThroughAnother ----
\* A name of a LET that is declared RECURSIVE and has no arguments finds the one of the call before, also if another definition stands between the two calls.
EXTENDS Integers
VARIABLE x
RECURSIVE A(_), C(_, _)
B(n) == A(n - 1)
A(n) == LET RECURSIVE r r == IF n = 1 THEN 5 ELSE r IN IF n = 0 THEN r ELSE B(n)
D(n, k) == C(n - 1, k + 1)
C(n, k) == LET RECURSIVE r r == IF n = 2 THEN 10 * k ELSE r IN IF n = 0 THEN r + k ELSE D(n, k)
Init == x = 0
Next == x < 3 /\ x' = x + A(1) - 4 + C(2, x) - C(2, x)
Inv == A(1) = 5 /\ C(2, x) = 10 * x + x + 2
====
