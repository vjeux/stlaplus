---- MODULE EndWithErrorBehind ----
\* The invariant fails for the first next state of a state, and the property for the second one.
EXTENDS Naturals
VARIABLES x, y
vars == <<x, y>>
Init == x = 0 /\ y = 0
Next == \/ x < 30 /\ x' = x + 1 /\ y' = 0
        \/ x < 30 /\ x' = x + 1 /\ y' = 1
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Inv == ~(x = 20 /\ y = 0)
Live == <>(IF x = 20 /\ y = 1 THEN y = "a" ELSE x > 99)
====
