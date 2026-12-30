---- MODULE WrittenFunctionThatDrawsFails ----
\* The same the other way round: TLC finds a behavior that violates the property, and there was none.
EXTENDS Integers, TLC
VARIABLE n
g == [i \in Nat |-> RandomElement(1..5) + i]
Init == n = 0
Next == n' = (n + 1) % 7 /\ (g[0] > 0 - 1 \/ n = 2)
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Pr == (n = 0) ~> (n = 3 /\ g[0] = 5)
====
