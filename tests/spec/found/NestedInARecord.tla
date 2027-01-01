---- MODULE NestedInARecord ----
EXTENDS Integers
\* The same in a field of a record.
VARIABLES v
Init == v = [n |-> 0, s |-> SUBSET {1}]
Next == v.n < 100 /\ v' = [n |-> v.n + 1, s |-> v.s \cup v.s]
====
