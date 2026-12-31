---- MODULE OwnSetInAConstraint ----
EXTENDS Integers, FiniteSets, OwnSets
\* java: OwnSets
\* The class is the user's own and extends one of TLC's values. The code took such a value for one of TLC's.
\* Here a constraint asks it: a state was found that TLC leaves out.
VARIABLES x, n, k
Two(a, c) == IF a = c THEN {} ELSE {a, c}
Init == x = {} /\ n = 0 /\ k = 0
Next == /\ x' = (IF n < 20 \/ k < 24 THEN Two((n % 4) + 1, (k % 4) + 1) ELSE {1})
        /\ \/ n' = (n + 1) % 24 /\ k' = k
           \/ k' = (k + 1) % 30 /\ n' = n
C == Evens(1..4)
Con == n + k < 40 \/ x \in C
====
