---- MODULE EnabledWithoutAnotherStateBad ----
\* The same with a counterexample: a behavior that stays in a state without a step to another one, where the fairness asks for nothing.
EXTENDS Integers
VARIABLES n, up
vars == <<n, up>>
Init == n \in 0..6 /\ up \in BOOLEAN
Next == \/ up /\ n < 5 /\ n' = n + 1 /\ up' = up
        \/ ~up /\ n % 2 = 0 /\ UNCHANGED vars
        \/ ~up /\ n = 3 /\ n' = 9 /\ up' = up
Con == n < 9
Spec == Init /\ [][Next]_vars /\ WF_vars(Next) /\ SF_n(Next)
Prop == <>(n = 5)
====
