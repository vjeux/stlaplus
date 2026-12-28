---- MODULE EnabledOfAnActionGoesBack ----
\* As EnabledGoesBack, but the fairness is about the action alone.
EXTENDS Integers
VARIABLES n, x
vars == <<n, x>>
f == <<5, 6, 7>>
Init == n = 0 /\ x = 0
Odd == n = 3 /\ x' = 1 /\ n' = 99 /\ (TRUE \/ f[9] = 1) /\ n > 50
Step == n < 6 /\ n' = n + 1 /\ x' = x
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Odd)
Prop == <>(n = 6)
====
