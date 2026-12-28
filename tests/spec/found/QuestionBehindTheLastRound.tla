---- MODULE QuestionBehindTheLastRound ----
\* The \E of the action ends at the first member of q for which it is TRUE, and never comes to the 4 behind it. The \E of the fairness goes on, and f[4] fails. q has several lengths, so there is a loop in the code.
EXTENDS Integers, Sequences
VARIABLES x, q
vars == <<x, q>>
f == <<3, 1, 2>>
Long(a, b, n) == [i \in 1..n |-> IF i = 7 THEN a ELSE IF i = 9 THEN b ELSE 1]
Init == x = 0 /\ q = Long(1, 3, 10)
A == x < 5 /\ ~(\E i \in 1..Len(q) : f[q[i]] = 1) /\ x' = x + 1 /\ q' = IF x = 3 THEN Long(2, 4, 12) ELSE Long(3, 1, 11 + x)
B == q[7] = 2 /\ x' = 0 /\ q' = Long(1, 3, 10)
Next == A \/ B
Spec == Init /\ [][Next]_vars /\ WF_x(x < 5 /\ ~(\E i \in 1..Len(q) : f[q[i]] = 0) /\ x' = 0)
Prop == []<>(x = 0)
====
