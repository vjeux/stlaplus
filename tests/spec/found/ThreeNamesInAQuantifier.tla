---- MODULE ThreeNamesInAQuantifier ----
\* One copy of the condition for each of 125,000 bindings has no room, so TLC did all of the action.
EXTENDS Integers, FiniteSets
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 12 /\ n' = n + 1 /\ a' = IF \A x, y, z \in 1..50 : x + y + z # n + 142 THEN 1 ELSE 0
====
