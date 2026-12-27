---- MODULE LastStatePlain ----
\* The invariant is violated in state 12, and nothing else happens. TLC's own behavior graph is not needed then.
EXTENDS Naturals, Sequences
VARIABLES n, q
Init == n = 0 /\ q \in {<<1>>, <<2>>}
Next == n < 40 /\ n' = n + 1 /\ q' = <<n>>
Spec == Init /\ [][Next]_<<n, q>> /\ WF_<<n, q>>(Next)
Inv == n < 11
Live == <>(n = 40)
Fair == []<>(Head(q) = 3) \/ <>[](n > 3)
====
