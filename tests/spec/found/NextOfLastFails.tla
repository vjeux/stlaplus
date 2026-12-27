---- MODULE NextOfLastFails ----
\* The invariant is violated in state 12, and in a next state of it a predicate of the temporal property can't be evaluated. TLC still puts this state into its behavior graph, so the second error comes, too.
EXTENDS Naturals, Sequences
VARIABLES n, q
Init == n = 0 /\ q = <<1>>
Next == n < 40 /\ n' = n + 1 /\ q' = IF n = 11 THEN <<>> ELSE <<n>>
Spec == Init /\ [][Next]_<<n, q>> /\ WF_<<n, q>>(Next)
Inv == n < 11
Live == <>(Head(q) = 30)
====
