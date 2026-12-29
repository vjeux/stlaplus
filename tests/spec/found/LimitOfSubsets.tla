---- MODULE LimitOfSubsets ----
\* SUBSET S is the one set that TLC lists without that limit, but a filter over it has it. After some answers there is code that only counts the members: 16,384 at most, and 32,768 at n = 40.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 41 /\ n' = n + 1 /\ a' = Cardinality({s \in SUBSET (1..15) : n = 40 \/ n \in s})
====
