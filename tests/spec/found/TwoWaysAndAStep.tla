---- MODULE TwoWaysAndAStep ----
\* As TwoWaysAndAConstraint, for the constraint of a step.
EXTENDS Integers
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = <<{[z \in {1, 2} |-> 1], <<1, 1>>}, 0>>
Next == n' = (n + 1) % 7 /\ v' = <<{[z \in {1, 2} |-> 1], <<1, 1>>}, n>>
Con == n = 4 => ({[z \in {m1, m2} |-> 1]} \subseteq v'[1] \/ TRUE)
====
