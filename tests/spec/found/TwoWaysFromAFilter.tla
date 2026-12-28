---- MODULE TwoWaysFromAFilter ----
\* The members of the set on the right are worked out in each state.
EXTENDS Integers
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = {}
Next == n' = (n + 1) % 7 /\ v' \in {IF n = 9 THEN {} ELSE {[z \in {1, 2} |-> 1], <<1, 1>>}}
Con == n = 4 => (([z \in {m1, m2} |-> 1] \in v') \/ TRUE)
====
