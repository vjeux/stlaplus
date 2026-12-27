---- MODULE KeptErrorNewTemporal ----
\* As KeptErrorTemporal, but the action writes a new function each time. The next state that fails comes out of a row itself, not only the one before it.
EXTENDS Integers
VARIABLES n, f
Init == n = 0 /\ f = [p \in {1, 2} \X {1, 2} |-> 0]
Next == n < 60 /\ n' = n + 1 /\ f' = [p \in {1, 2} \X {1, 2} |-> n]
Spec == Init /\ [][Next]_<<n, f>> /\ WF_n(Next)
Late == <>(n > 50 /\ f + 1 = 2)
====
