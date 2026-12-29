---- MODULE StatesOfAComponentBad ----
\* The counterexample stays in a component of two states, and what it needs is said by one of its states, not by a step. The state in between leads nowhere, so the two have the numbers 0 and 2, and none of these looks like the answer of the only test of states.
EXTENDS Integers
VARIABLES x
Init == x = 0
Next == \/ x = 0 /\ x' \in {1, 2}
        \/ x = 2 /\ x' = 0
Spec == Init /\ [][Next]_x /\ WF_x(Next)
Stays == <>[](x # 2)
====
