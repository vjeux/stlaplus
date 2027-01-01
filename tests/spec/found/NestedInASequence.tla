---- MODULE NestedInASequence ----
EXTENDS Integers, Sequences
\* The same in a sequence that gets a new first member.
VARIABLES n, v
Init == n = 0 /\ v = <<SUBSET {1}, 2>>
Next == n < 100 /\ n' = n + 1 /\ v' = [v EXCEPT ![1] = v[1] \cup v[1]]
====
