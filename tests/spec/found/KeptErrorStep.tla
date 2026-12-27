---- MODULE KeptErrorStep ----
\* The same in a property of steps.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f
Init == n = 0 /\ f = [p \in {1, 2} \X {1, 2} |-> 0]
Next == n < 60 /\ n' = n + 1 /\ f' = f
Spec == Init /\ [][Next]_<<n, f>>
Step == [][n < 50 \/ f' + 1 = 2]_n
====
