---- MODULE UnchangedInAnotherOrder ----
\* In an action, UNCHANGED <<x, f[x]>> gives x' its value. In <<Next>>_vars, f[x'] is worked out with the x' of the next state, also if x has changed, and f[4] fails.
EXTENDS Integers
VARIABLES n, x
vars == <<n, x>>
f == <<5, 6, 7>>
Init == n = 0 /\ x = 1
Odd == UNCHANGED <<x, f[x]>> /\ n > 50 /\ n' = 99
Step == n < 6 /\ n' = n + 1 /\ x' = x + 1
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 3)
====
