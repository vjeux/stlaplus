---- MODULE TypedInInterval ----
\* A model value without a type is in no interval. For one with a type TLC fails.
EXTENDS Integers, FiniteSets
CONSTANTS A_1, m
VARIABLES n, x, s
Init == n = 0 /\ x = A_1 /\ s = 0..2
Next == n < 9 /\ n' = n + 1 /\ s' = 0..(n % 3) /\ x' = x
Inv == m \notin s /\ (n < 6 \/ x \notin s)
====
