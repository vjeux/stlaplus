---- MODULE WrittenFunctionOfItselfThatDraws ----
\* As WrittenFunctionThatDraws, with a function that uses itself.
EXTENDS Integers, TLC
VARIABLE n
g[i \in Nat] == IF i = 0 THEN RandomElement(1..5) ELSE g[i - 1]
Init == n = 0
Next == n' = (n + 1) % 7 /\ (g[1] > 0 - 1 \/ n = 2)
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Pr == (n = 0) ~> (n = 3 /\ g[1] = 2)
====
