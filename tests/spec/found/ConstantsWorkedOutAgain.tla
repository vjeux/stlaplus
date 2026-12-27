---- MODULE ConstantsWorkedOutAgain ----
EXTENDS Integers, FiniteSets, TLC, Sequences
CONSTANTS C, D, E, F, G
VARIABLES n, x
Random == RandomElement({1, 2, 3})
Prints == PrintT("worked out") /\ TRUE
Kept == UNION {SUBSET {1, 2}, SUBSET {2, 3}}
Fine == CHOOSE f \in [1..3 -> 1..3] : f[1] + f[2] = 5
Rec == [b |-> 2, a |-> 1]
Init == n = 0 /\ x = "0"
Next == n < 4 /\ n' = n + 1 /\ \/ x' = ToString(Cardinality({y \in 1..n : E[1] = 2}))
                               \/ (\E d \in D : x' = ToString(d)) /\ ToString(F) # ""
                               \/ G /\ x' = ToString(<<F, C>>)
====
