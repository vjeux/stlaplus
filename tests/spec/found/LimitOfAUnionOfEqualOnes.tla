---- MODULE LimitOfAUnionOfEqualOnes ----
\* 10,000 times the same number and 10,001 others.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 2 /\ n' = n + 1 /\ a' = Cardinality({x * 0 : x \in 1..10000} \cup {x + 20000 + n : x \in 1..10001})
====
