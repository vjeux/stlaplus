---- MODULE SymmetryOfNone ----
\* As SymmetryOfOne, without temporal properties and with an empty set beside the one: the first states come from the code, too, and all of them stay in the store.
\* warnings
\* count: the end: only the way to the error
EXTENDS Integers, TLC
CONSTANTS Node, Other
VARIABLES n, at
Init == n = 0 /\ at \in Node
Up == n < 40 /\ n' = n + 1 /\ at' = at
Back == n > 3 /\ n < 40 /\ n' = 0 /\ at' \in Node
Next == Up \/ Back
Inv == n <= 40 /\ at \in Node
Alike == Permutations(Node) \cup Permutations(Other)
====
