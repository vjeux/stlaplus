---- MODULE TwoWaysOutside ----
\* A state outside of the constraints never gets a fingerprint, so its invariants see the set as it was written, too.
EXTENDS Integers
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = {<<1, 1>>}
Next == n < 7 /\ n' = n + 1 /\ v' = {[z \in {1, 2} |-> 1], <<1, 1>>}
Con == n < 5
Inv == n > 4 => ([z \in {m1, m2} |-> 1] \in v \/ TRUE)
====
