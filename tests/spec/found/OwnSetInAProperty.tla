---- MODULE OwnSetInAProperty ----
EXTENDS Integers, FiniteSets, OwnSets
\* java: OwnSets
\* Once three seconds are over, TLC checks the property in between, and with nearly all states it finds the behavior there, with another trace.
\* options: -lncheck final
\* The class is the user's own and extends one of TLC's values. The code took such a value for one of TLC's.
\* Here a temporal property asks it: the behavior that breaks it was not found.
VARIABLES x, n, k
Two(a, c) == IF a = c THEN {} ELSE {a, c}
Init == x = {} /\ n = 0 /\ k = 0
Next == /\ x' = (IF n < 20 \/ k < 24 THEN Two((n % 4) + 1, (k % 4) + 1) ELSE {1})
        /\ \/ n' = (n + 1) % 24 /\ k' = k
           \/ k' = (k + 1) % 30 /\ n' = n
C == Evens(1..4)
Spec == Init /\ [][Next]_<<x, n, k>> /\ WF_<<x, n, k>>(Next)
Good == <>[](n + k < 40 \/ x \in C)
====
