---- MODULE LimitOfAFilter ----
\* At n = 499 the filter keeps 20,001 members, and TLC lists at most `-maxSetSize`. The code went on and said that there is no error.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x \in 0..(n + 19501) : x % 7 # 9})
====
