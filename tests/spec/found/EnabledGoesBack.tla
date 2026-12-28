---- MODULE EnabledGoesBack ----
\* Behind the last variable that gets a value, TLC evaluates TRUE \/ f[9] = 1 as a formula when it makes the next states, and never comes to f[9]. ENABLED <<Next>>_vars goes back to it when n > 50 does not hold, and fails.
EXTENDS Integers
VARIABLES n, x
vars == <<n, x>>
f == <<5, 6, 7>>
Init == n = 0 /\ x = 0
Odd == n = 3 /\ x' = 1 /\ n' = 99 /\ (TRUE \/ f[9] = 1) /\ n > 50
Step == n < 6 /\ n' = n + 1 /\ x' = x
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 6)
====
