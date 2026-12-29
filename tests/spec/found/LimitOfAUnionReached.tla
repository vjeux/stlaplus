---- MODULE LimitOfAUnionReached ----
\* Exactly 20,000 for TLC: no error, whoever makes the union.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x % 1000 : x \in 0..(n + 19499)} \cup {0 - n}) + Cardinality({x % 7 : x \in 0..(n - 399)} \cup (0..(n + 19406)))
====
