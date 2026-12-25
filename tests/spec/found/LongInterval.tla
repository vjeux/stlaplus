---- MODULE LongInterval ----
EXTENDS Integers
VARIABLES n, x
Init == n = 0 /\ x = 0
Next == n < 40 /\ n' = n + 1 /\ x' = IF ((0 - 40)..(2147483600 + n)) = (0..n) THEN 1 ELSE 0
====
