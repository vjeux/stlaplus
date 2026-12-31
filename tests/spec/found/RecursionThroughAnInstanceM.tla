---- MODULE RecursionThroughAnInstanceM ----
EXTENDS Integers
CONSTANT m
RECURSIVE C(_, _)
D(n) == C(n - 1, 0)
C(n, k) == LET RECURSIVE r r == IF n = 2 THEN m * k ELSE r IN IF n = 0 THEN r ELSE D(n)
====
