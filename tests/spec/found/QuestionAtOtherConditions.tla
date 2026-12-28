---- MODULE QuestionAtOtherConditions ----
\* The action asks for f[x] only where y = 1, and there x is always in the domain. The fairness asks for it everywhere, so TLC fails at the first state with x = 4, although code has made all of its next states.
EXTENDS Integers
VARIABLES x, y
vars == <<x, y>>
f == <<3, 1, 2>>
Init == x = 1 /\ y = 1
A == y = 1 /\ x' = f[x] + 1 /\ y' = 0
B == y = 0 /\ x' = (x % 3) + 1 /\ y' = 1
Next == A \/ B
Spec == Init /\ [][Next]_vars /\ WF_vars(f[x] > 1 /\ B)
Prop == []<>(y = 1)
====
