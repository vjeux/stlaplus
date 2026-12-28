---- MODULE ValueThatCannotBeCompared ----
\* TLC evaluates <<Next>>_vars for each step, and compares there also the value of an action that goes on to no next state: {"a"} with {4}. That is an error, although all next states are found.
EXTENDS Integers
VARIABLES s, n
vars == <<s, n>>
Init == s = {1} /\ n = 0
Odd == n = 4 /\ s' = {"a"} /\ n' = n + 1 /\ n > 5
Step == n < 9 /\ n' = n + 1 /\ s' = {n}
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 9)
====
