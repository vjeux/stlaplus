---- MODULE LimitOfAnImageOfTwo ----
\* The same with two names: 143 times 143 members, most of them equal.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x + y : x \in 0..(n - 357), y \in 0..142})
====
