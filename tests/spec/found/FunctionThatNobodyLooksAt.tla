---- MODULE FunctionThatNobodyLooksAt ----
\* The same with a function: TLC only works its values out when it compares it, and g[3] fails.
EXTENDS Integers
VARIABLES f, n
vars == <<f, n>>
g == [i \in {1, 2} |-> i]
Init == f = [i \in 1..3 |-> 0] /\ n = 0
Odd == n = 4 /\ f' = [i \in 1..3 |-> g[i] + n] /\ n' = n + 1 /\ n > 5
Step == n < 9 /\ n' = n + 1 /\ f' = [f EXCEPT ![2] = n]
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 9)
====
