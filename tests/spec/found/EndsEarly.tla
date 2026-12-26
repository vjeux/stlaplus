---- MODULE EndsEarly ----
\* TLC ends the search in the middle here, as soon as a behavior has reached a node after which everything is allowed. The search by code must not go on.
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
Next == \/ x < 40 /\ x' = x + 1 /\ y' \in {y, IF x = 25 THEN 1 ELSE y}
        \/ x = 40 /\ x' = 0 /\ y' = 0
Spec == Init /\ [][Next]_<<x, y>>
P == [](x = 3 => [](y = 0))
====
