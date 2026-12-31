---- MODULE RecursionWithCoverage ----
\* As RecursionThroughAnother, but with -coverage: there nobody looks at the definitions beforehand (`Stirs`), and the name found itself.
\* options: -coverage 1
EXTENDS Integers
VARIABLE x
RECURSIVE C(_, _)
D(n) == C(n - 1, 0)
C(n, k) == LET RECURSIVE r r == IF n = 2 THEN 10 * k ELSE r IN IF n = 0 THEN r ELSE D(n)
Init == x = 0
Next == x < 40 /\ x' = x + 1
Inv == C(2, x) = 10 * x
====
