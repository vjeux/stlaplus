---- MODULE ValueOfTheFirstState ----
\* As in ValueThatCannotBeCompared, but no step ever changes s, and s has so many different values that a state only has the number of one. So the value of Odd can only be compared with those of the initial states.
EXTENDS Integers
VARIABLES s, n
vars == <<s, n>>
Init == s \in {{{<<i, j>>}} : i \in 1..20, j \in 1..20} /\ n = 0
Odd == n = 4 /\ s' = {{<<"a", 1>>}} /\ n' = n + 1 /\ n > 5
Step == n < 6 /\ n' = n + 1 /\ s' = s
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 6)
====
