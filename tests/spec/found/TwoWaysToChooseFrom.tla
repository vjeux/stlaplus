---- MODULE TwoWaysToChooseFrom ----
\* x' \in S takes a member as it was written, too. TLC sorts S for that, but not the sets in it.
EXTENDS Integers
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = {}
Next == n' = (n + 1) % 7 /\ v' \in {{[z \in {1, 2} |-> 1], <<1, 1>>}}
Con == n = 4 => ([z \in {m1, m2} |-> 1] \in v' \/ TRUE)
====
