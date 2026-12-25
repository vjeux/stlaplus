---- MODULE LongAgainstModelValue ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
CONSTANT m1
Init == n = 0 /\ x = 0
Next == n < 40 /\ n' = n + 1 /\ x' = IF ((0 - 40)..(2147483600 + n)) = m1 THEN 1 ELSE 0
====
