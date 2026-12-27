---- MODULE PrintOutside ----
\* TLC does Up itself, because it prints. For n = 10 the first next state is inside of the constraint, and the invariant holds there; the second one is outside and breaks it.
EXTENDS Integers, TLC
VARIABLES n
Init == n = 0
Up == PrintT(<<"up", n>>) /\ n' \in {n + 1, n + 100}
Back == n > 3 /\ n' = 0
Next == Up \/ Back
Small == n < 50
Inv == n # 110
====
