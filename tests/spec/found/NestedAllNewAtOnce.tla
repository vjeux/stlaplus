---- MODULE NestedAllNewAtOnce ----
EXTENDS Integers
\* Each state has a set of its own with 150 levels, and no other state has one of them. TLC lists the whole once. Whoever gave each level a list and a number came to no end.
VARIABLES n, v
RECURSIVE F(_, _)
F(k, m) == IF k = 0 THEN {} ELSE F(k - 1, m) \cup [k : {(1000 * m) + k}, t : 1..2]
Init == n = 0 /\ v = {}
Next == n < 600 /\ n' = n + 1 /\ v' = F(150, n)
Inv == n = 0 \/ [k |-> (1000 * (n - 1)) + 150, t |-> 2] \in v
====
