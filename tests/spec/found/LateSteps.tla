---- MODULE LateSteps ----
\* What the fairness says about a step is worked out when the check asks for it: here in components with several states, for steps from a state to itself, and for weak and strong fairness of parts of the next-state relation.
EXTENDS Integers
VARIABLES x, y, turn
vars == <<x, y, turn>>
Init == x = 0 /\ y = 0 /\ turn \in {"a", "b"}
A == turn = "a" /\ x' = (x + 1) % 3 /\ turn' = "b" /\ y' = y
B == turn = "b" /\ turn' = "a" /\ x' = x /\ y' = IF x = 2 THEN (y + 1) % 4 ELSE y
Skip == x > 0 /\ x' = 0 /\ UNCHANGED <<y, turn>>
Stay == UNCHANGED vars
Next == A \/ B \/ Skip \/ Stay
Spec == Init /\ [][Next]_vars /\ WF_vars(A) /\ SF_vars(B) /\ WF_<<y, x>>(Skip)
Prop == []<>(turn = "a") /\ []<><<A>>_x
====
