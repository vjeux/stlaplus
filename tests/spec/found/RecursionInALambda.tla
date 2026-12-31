---- MODULE RecursionInALambda ----
\* A name of a LET that is declared RECURSIVE and has no arguments, in a LAMBDA: it finds the one of the call before, also through D. A LAMBDA is no child of the argument that it is, so whoever looks for such names has to look into it.
\* Two calls with the same arguments give another value each time, because C(2, x) has another k. So no value may be kept for the arguments alone.
EXTENDS Integers
VARIABLE x
RECURSIVE C(_, _)
Ap(F(_), n) == F(n)
D(n) == C(n - 1, 0)
C(n, k) == Ap(LAMBDA i : LET RECURSIVE r r == IF i = 2 THEN 10 * k ELSE r IN IF i = 0 THEN r ELSE D(i), n)
Init == x = 0
Next == x < 40 /\ x' = x + 1
Inv == C(2, x) = 10 * x /\ C(2, x + 1) = 10 * x + 10
====
