---- MODULE TwoWaysBehindTheChoice ----
\* The rest of the action sees the value before it is sorted as well: no constraint is needed.
EXTENDS Integers
CONSTANTS m1, m2
VARIABLES n, a, v
Init == n = 0 /\ a = 0 /\ v = {}
Next == n < 7 /\ n' = n + 1 /\ v' \in {{[z \in {1, 2} |-> 1], <<1, 1>>}} /\ a' = IF n > 3 /\ [z \in {m1, m2} |-> 1] \in v' THEN 1 ELSE 0
====
