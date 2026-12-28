---- MODULE AllInAnotherOrder ----
\* In an action TLC takes the members of \A in the order 1, 3, 2, and ends at 3. In <<Next>>_vars it takes 1, 2, 3, and f[2] fails.
EXTENDS Integers
VARIABLES n, x
vars == <<n, x>>
f == [i \in {1, 3} |-> i]
Init == n = 0 /\ x = 0
Odd == (\A i \in 1..3 : IF i = 2 THEN f[2] = 7 ELSE i = 3 => n > 50) /\ x' = 1 /\ n' = 99
Step == n < 6 /\ n' = n + 1 /\ x' = x
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 6)
====
