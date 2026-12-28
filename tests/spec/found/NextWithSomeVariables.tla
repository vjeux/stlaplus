---- MODULE NextWithSomeVariables ----
\* <<Next>>_x is not enabled where only y can change, although there is a step to another state. So a behavior that only changes y from x = 3 on is fair, and it is a counterexample.
EXTENDS Integers
VARIABLES x, y
vars == <<x, y>>
Init == x = 0 /\ y = 0
Up == x < 3 /\ x' = x + 1 /\ y' = y
Turn == y' = 1 - y /\ x' = x
Next == Up \/ Turn
Spec == Init /\ [][Next]_vars /\ WF_x(Next)
Prop == <>(x = 4)
====
