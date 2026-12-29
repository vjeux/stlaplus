---- MODULE LimitOfAUnionOneMore ----
\* The first set has 10,000 members as it was written, two of them equal. With 10,001 more that is one too many for TLC, and 20,000 different ones would fit.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 2 /\ n' = n + 1 /\ a' = Cardinality({(x + n) % 9999 : x \in 1..10000} \cup {x + 20000 + n : x \in 1..10001})
====
