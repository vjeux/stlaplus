---- MODULE GroupFails ----
\* One member of the group fails in TLC, in a state that comes late; the ones before it have made their next states.
EXTENDS Naturals, TLC
VARIABLES x, y
F == [i \in 1..29 |-> i]
Init == x = 0 /\ y = 0
Step(i) == /\ x' = (x + F[IF x = 28 /\ y = 3 THEN i ELSE 1 + (i % 29)]) % 30 /\ y' = (IF x = 29 THEN (y + 1) % 5 ELSE y)
Next == \E i \in 1..30 : Step(i)
====
