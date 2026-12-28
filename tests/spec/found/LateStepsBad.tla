---- MODULE LateStepsBad ----
\* The same with a counterexample that only the late steps show: Skip can come again and again before x is 2.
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
Prop == []<>(y = 3)
====
