---- MODULE NestedAndThenOthers ----
EXTENDS Integers
\* A set that grows for 120 steps, and then states that only do something else. The code has to keep them, although the set is made of 360 others.
VARIABLES n, v, a, b
Init == n = 0 /\ v = {} /\ a = 0 /\ b = 0
Add == n < 120 /\ n' = n + 1 /\ v' = v \cup [k : {n}, t : 1..2] /\ UNCHANGED <<a, b>>
Work == n % 40 = 0 /\ ((a < 20 /\ a' = a + 1 /\ b' = b) \/ (b < 20 /\ b' = b + 1 /\ a' = a)) /\ UNCHANGED <<n, v>>
Next == (a + b = 0 /\ Add) \/ Work
Inv == n = 0 \/ [k |-> n - 1, t |-> 2] \in v
====
