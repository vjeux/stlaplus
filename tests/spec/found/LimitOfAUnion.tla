---- MODULE LimitOfAUnion ----
\* TLC copies the 20,000 values of the image as they were written, and -5 is one too many. The set has 1,001 members.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x % 1000 : x \in 0..(n + 19500)} \cup {0 - 5})
====
