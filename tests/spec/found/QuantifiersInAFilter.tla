---- MODULE QuantifiersInAFilter ----
\* The same with quantifiers inside of each other, in the condition of a filter.
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 12 /\ n' = n + 1 /\ a' = Cardinality({x \in 1..40 : \E y \in 1..40 : \E z \in 1..40 : x * y + z = 1500 + (n * 9)})
====
