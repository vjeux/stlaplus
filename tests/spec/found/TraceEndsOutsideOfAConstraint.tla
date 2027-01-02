---- MODULE TraceEndsOutsideOfAConstraint ----
\* The first next state is outside of the constraint, and there Inv lists s', which the next ones go through. Made again for the trace, nobody asked Inv (Exact.again): another state came first, and the trace ended with that one.
EXTENDS Integers, FiniteSets
VARIABLES n, s, q
Init == n = 0 /\ s = {} /\ q = [a |-> 0, b |-> 0]
Next == n < 600 /\ n' = n + 1 /\ s' = [a : {3, 4}, b : {0, 1}] \cup [a : {1, 2}, b : {0, 1}] /\ (q' = [a |-> 0, b |-> 0] \/ q' \in s')
Con == q.a # 0 \/ n < 3
Inv == Cardinality(s) < 100
Spec == Init /\ [][Next]_<<n, s, q>>
Prop == [][n < 550 \/ q'.a = 0 \/ q'.a = 2 \/ q'.zz = 1]_<<n, s, q>>
====
