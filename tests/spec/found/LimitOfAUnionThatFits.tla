---- MODULE LimitOfAUnionThatFits ----
\* The same with one member fewer: 20,000 as they were written.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 2 /\ n' = n + 1 /\ a' = Cardinality({(x + n) % 9999 : x \in 1..10000} \cup {x + 20000 + n : x \in 1..10000})
====
