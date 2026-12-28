---- MODULE TwoWaysAndAConstraint ----
\* TLC sorts a value of a state for its fingerprint. A constraint sees it before that, with both members, and the tuple can't be compared with what it asks for.
EXTENDS Integers
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = {[z \in {1, 2} |-> 1], <<1, 1>>}
Next == n < 7 /\ n' = n + 1 /\ v' = {[z \in {1, 2} |-> 1], <<1, 1>>}
Con == n % 2 = 1 => ([z \in {m1, m2} |-> 1] \in v \/ TRUE)
====
