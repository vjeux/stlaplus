---- MODULE SymmetryOfOne ----
\* A SYMMETRY of one model value has no permutation that changes anything. TLC warns, and has nothing to do for it: then the store can have the states as without it.
\* warnings
\* count: checked at the end, with a store
EXTENDS Integers, TLC
CONSTANT Node
VARIABLES n, at
Init == n = 0 /\ at \in Node
Up == n < 40 /\ n' = n + 1 /\ at' = at
Back == n > 3 /\ n' = 0 /\ at' \in Node
Next == Up \/ Back
Spec == Init /\ [][Next]_<<n, at>> /\ WF_<<n, at>>(Up)
Inv == n <= 40 /\ at \in Node
Far == <>(n > 3)
Alike == Permutations(Node)
====
