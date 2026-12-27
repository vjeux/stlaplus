---- MODULE KeptErrorInMemory ----
\* The same for a state on the last page, which TLC never writes.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f
Init == n \in 1..9000 /\ f = [p \in {1, 2} \X {1, 2} |-> 0]
Next == n = 8999 /\ UNCHANGED n /\ f' = f /\ f + 1 = 2
====
