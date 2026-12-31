---- MODULE OwnSetOfTwo ----
EXTENDS Integers, FiniteSets, OwnSets
\* java: OwnSets
\* The class is the user's own and extends one of TLC's values. The code took such a value for one of TLC's.
\* Here the same for the union of two sets, in a property about steps.
VARIABLES x, n, k
Two(a, c) == IF a = c THEN {} ELSE {a, c}
Init == x = {} /\ n = 0 /\ k = 0
Next == /\ x' = (IF n < 20 \/ k < 24 THEN Two((n % 4) + 1, (k % 4) + 1) ELSE {1})
        /\ \/ n' = (n + 1) % 24 /\ k' = k
           \/ k' = (k + 1) % 30 /\ n' = n
C == Both({1, 2}, {3})
Spec == Init /\ [][Next]_<<x, n, k>>
Steps == [][n + k < 40 \/ C \subseteq (x \cup 1..3)]_<<x, n, k>>
====
