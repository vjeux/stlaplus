---- MODULE ArgumentAgainInAFunction ----
\* The same in an operator that uses itself, for which the compiler makes a function: that only gets values.
EXTENDS Integers
VARIABLES n, m
RECURSIVE R(_, _)
R(x, k) == IF k <= 0 THEN ENABLED (n' = 7 /\ m' = x) ELSE x >= 0 /\ R(x, k - 1)
D(x) == x >= 0 /\ R(x, n + 1)
Init == n = 0 /\ m = 0
Next == n < 3 /\ n' = n + 1 /\ m' = n
Ac == D(n') /\ (n = 2 => D(m'))
====
