---- MODULE OwnSetLateInAProperty ----
EXTENDS Integers, FiniteSets, OwnSets
\* java: OwnSets
\* The class is the user's own and extends one of TLC's values. The code took such a value for one of TLC's.
\* Here Java loads the class in the middle of the search. Then TLC goes on alone: the code gives back its states, and the behavior graph.
\* That was right before as well, because the code didn't know this operator. This case is for the way back to TLC.
VARIABLES x, n, k
Two(a, c) == IF a = c THEN {} ELSE {a, c}
Init == x = {} /\ n = 0 /\ k = 0
Next == /\ x' = (IF n < 20 \/ k < 24 THEN Two((n % 4) + 1, (k % 4) + 1) ELSE {1})
        /\ \/ n' = (n + 1) % 24 /\ k' = k
           \/ k' = (k + 1) % 30 /\ n' = n
Spec == Init /\ [][Next]_<<x, n, k>> /\ WF_<<x, n, k>>(Next)
Good == <>[](n + k < 40 \/ x \in Evens(1..4))
====
