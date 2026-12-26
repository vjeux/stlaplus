---- MODULE TwoArguments ----
\* The analysis looks at D0(k - 1, q) with both arguments, and each of them stands in the scope of the call before it: that took 2^60 steps.
EXTENDS Integers
VARIABLES n, a
RECURSIVE D0(_, _)
D0(k, q) == k = 0 \/ (((n + a + q * 8 + k) % 13 < 9) /\ D0(k - 1, q))
Init == n = 0 /\ a \in 0..2
Step == n' = (n + 1) % 400 /\ a' = (a + n) % 3
A1 == n' = n /\ a' = (a + 1) % 4 /\ D0(2, a')
Next == Step \/ A1
====
