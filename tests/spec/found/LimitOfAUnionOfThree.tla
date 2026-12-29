---- MODULE LimitOfAUnionOfThree ----
\* Nothing new comes with 7, so the values of the image are still there as they were written when -5 comes.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality(({x % 1000 : x \in 0..(n + 19500)} \cup {7}) \cup {0 - n})
====
