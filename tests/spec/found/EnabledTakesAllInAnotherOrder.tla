---- MODULE EnabledTakesAllInAnotherOrder ----
\* The same with \A: as a formula it takes 1, 2, 3 and ends at 2; ENABLED <<Next>>_vars takes 1, 3, 2, and f[3] fails.
EXTENDS Integers
VARIABLES n, x
vars == <<n, x>>
f == <<5, 6>>
Init == n = 0 /\ x = 0
Odd == n = 3 /\ x' = 1 /\ n' = 99 /\ (\A i \in 1..3 : f[i] = 5)
Step == n < 6 /\ n' = n + 1 /\ x' = x
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 6)
====
