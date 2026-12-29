---- MODULE DivisorThatBecomesZero ----
\* At n = 900 the divisor is 0: TLC says which operator failed, and where.
EXTENDS Integers
VARIABLES n, d, a
Init == n = 0 /\ d = 900 /\ a = 0
Next == n < 2000 /\ n' = n + 1 /\ d' = 899 - n /\ a' = (n + 700) % d
====
