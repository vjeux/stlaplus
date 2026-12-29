---- MODULE LimitOfAUnionWithALargeSet ----
\* The image has 101 values and 7 members, and 19,934 others come from the interval: 20,035 for TLC, 19,941 without the equal ones.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x % 7 : x \in 0..(n - 399)} \cup (0..(n + 19441)))
====
