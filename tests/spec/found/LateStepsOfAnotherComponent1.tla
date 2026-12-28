---- MODULE LateStepsOfAnotherComponent1 ----
\* Two components. In the one with c = 1 it only looks as if there could be a counterexample. The other one is a counterexample, and what its steps say has to be known as well when TLC looks at it.
EXTENDS Integers
VARIABLES c, n
vars == <<c, n>>
Init == c \in {0, 1} /\ n = 0
A == n' = (n + 1) % 3 /\ c' = c
B == n = 2 /\ n' = 1 /\ c' = c
Next == A \/ B
Spec == Init /\ [][Next]_vars /\ WF_vars(A)
Prop == []<>(c = 1 /\ n = 1)
====
