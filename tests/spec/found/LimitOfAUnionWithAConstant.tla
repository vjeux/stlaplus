---- MODULE LimitOfAUnionWithAConstant ----
\* The image doesn't depend on the state, so the evaluator works it out while code is made. TLC still copies it as it was written.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x % 1000 : x \in 0..19999} \cup {0 - n})
====
