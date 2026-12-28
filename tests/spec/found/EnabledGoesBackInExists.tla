---- MODULE EnabledGoesBackInExists ----
\* The same with the members of \E: 1 is enough for the next states, and ENABLED <<Next>>_vars also comes to f[4].
EXTENDS Integers
VARIABLES n, x
vars == <<n, x>>
f == <<5, 6, 7>>
Init == n = 0 /\ x = 0
Odd == n = 3 /\ x' = 1 /\ n' = 99 /\ (\E i \in 1..4 : f[i] > 4) /\ n > 50
Step == n < 6 /\ n' = n + 1 /\ x' = x
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 6)
====
