---- MODULE NestedInUnions ----
EXTENDS Integers
\* Here no object stands there twice. Each step goes through all levels again, and after 400 steps one state took seconds.
VARIABLES n, v
Init == n = 0 /\ v = SUBSET {1}
Next == n < 1500 /\ n' = n + 1 /\ v' = UNION {v, {{n % 5}}}
Inv == n < 1200 \/ {n} \notin v
====
