---- MODULE LimitOfAUnionAfterAnother ----
\* Equal members of the first set still count in the second union.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 2 /\ n' = n + 1 /\ a' = Cardinality(({(x + n) % 10 : x \in 1..10000} \cup {x + 20000 + n : x \in 1..9000}) \cup {x + 50000 : x \in 1..1001})
====
