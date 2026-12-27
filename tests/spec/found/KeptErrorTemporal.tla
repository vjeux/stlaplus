---- MODULE KeptErrorTemporal ----
\* f is a function that TLC keeps as it was written, and the error in the property shows that.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f
Init == n = 0 /\ f = [p \in {1, 2} \X {1, 2} |-> 0]
Next == n < 60 /\ n' = n + 1 /\ f' = f
Spec == Init /\ [][Next]_<<n, f>> /\ WF_n(Next)
Late == <>(n > 50 /\ f + 1 = 2)
====
