---- MODULE DeadlockInTheFirstState ----
\* One of two first states has no next state.
EXTENDS Integers
VARIABLE x
Init == x \in {1, 2}
Next == x > 1 /\ x < 50 /\ x' = x + 1
====
