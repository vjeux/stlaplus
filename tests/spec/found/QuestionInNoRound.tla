---- MODULE QuestionInNoRound ----
\* The action asks for f[x] in each round of its \E, but q is empty where x is outside of the domain. So nothing is known about f[x] there, and the fairness asks for it, too: TLC fails. q is long enough for a loop in the code.
EXTENDS Integers, Sequences
VARIABLES x, q
vars == <<x, q>>
f == <<3, 1, 2>>
Long == [i \in 1..40 |-> i % 5]
Init == x = 1 /\ q = Long
A == \E i \in 1..Len(q) : f[x] # 9 + i /\ x' = x + 1 /\ q' = IF x > 2 THEN <<>> ELSE q
B == x > 3 /\ x < 6 /\ x' = x + 1 /\ q' = q
C == x = 6 /\ x' = 1 /\ q' = Long
Next == A \/ B \/ C
Spec == Init /\ [][Next]_vars /\ WF_vars(f[x] > 0 /\ C)
Prop == []<>(x = 1)
====
