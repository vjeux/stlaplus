---- MODULE EnabledWithoutAnotherStateFails ----
\* The same in a state that has no step to another one: there ENABLED <<Next>>_vars is worked out in any case, and the error has to come at this state, not after the search.
EXTENDS Integers
VARIABLES n, x
vars == <<n, x>>
f == <<5, 6, 7>>
Init == n = 0 /\ x \in 0..1
Odd == n = 3 /\ x = 1 /\ x' = 1 /\ n' = 99 /\ (TRUE \/ f[9] = 1) /\ n > 50
Step == n < 9 /\ (n # 3 \/ x = 0) /\ n' = n + 1 /\ x' = x
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n \in {3, 9})
====
