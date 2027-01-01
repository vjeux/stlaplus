---- MODULE TypedOrNotAndASetMissed ----
\* As TypedOrNotAndASet, and the other way round: {n} = y is never true, so the code had no next state, and the run ended without an error.
EXTENDS Integers
CONSTANTS A_1, k
VARIABLES n, y
Init == n = 0 /\ y \in {A_1, k}
Next == \/ n < 5 /\ n' = n + 1 /\ y' = y
        \/ n = 5 /\ {n} = y /\ n' = 9 /\ y' = y
====
