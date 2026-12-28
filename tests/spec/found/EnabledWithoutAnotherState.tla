---- MODULE EnabledWithoutAnotherState ----
\* ENABLED <<Next>>_vars: some states have a step to another one, some only to themselves, some only one that the constraint cuts off, and some none.
EXTENDS Integers
VARIABLES n, up
vars == <<n, up>>
Init == n \in 0..6 /\ up \in BOOLEAN
Next == \/ up /\ n < 5 /\ n' = n + 1 /\ up' = up
        \/ ~up /\ n % 2 = 0 /\ UNCHANGED vars
        \/ ~up /\ n = 3 /\ n' = 9 /\ up' = up
Con == n < 9
Spec == Init /\ [][Next]_vars /\ WF_vars(Next) /\ SF_n(Next)
Prop == <>(n = 5) \/ <>[](~ENABLED <<Next>>_vars)
====
