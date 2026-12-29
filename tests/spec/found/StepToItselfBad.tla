---- MODULE StepToItselfBad ----
\* Both states lie in one component, and every step between them is an x' # x. The counterexample stays in one state for ever, so all it needs is the step from that state to itself, the last one in its list.
EXTENDS Integers
VARIABLES x
Init == x = 0
Next == x' = 1 - x
Spec == Init /\ [][Next]_x
Moves == []<><<x' # x>>_x
====
