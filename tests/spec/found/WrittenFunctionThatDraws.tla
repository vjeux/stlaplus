---- MODULE WrittenFunctionThatDraws ----
\* TLC keeps g as it was written, so each time that somebody applies it the generator gives its next number, in the action and in the property. A value counted as harmless whatever still stood in it, and so the property was worked out at another time than in TLC, or less often:
\* there was a behavior that violates it, where TLC finds none.
EXTENDS Integers, TLC
VARIABLE n
g == [i \in Nat |-> RandomElement(1..5) + i]
Init == n = 0
Next == n' = (n + 1) % 7 /\ (g[0] > 0 - 1 \/ n = 2)
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Pr == (n = 0) ~> (n = 3 /\ g[0] = 2)
====
