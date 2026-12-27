---- MODULE KeptErrorActionIf ----
\* f is a function that TLC keeps as it was written, and the error shows that.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f
Init == n = 0 /\ f = [p \in {1, 2} \X {1, 2} |-> 0]
Next == n < 60 /\ n' = n + 1 /\ f' = f /\ (IF n < 50 THEN TRUE ELSE (IF f THEN 1 ELSE 2) = 1)
====
