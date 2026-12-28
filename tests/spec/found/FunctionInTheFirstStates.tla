---- MODULE FunctionInTheFirstStates ----
\* f is kept as it was written, because its domain has no list. TLC has worked out its values for the fingerprint, so the first states with it can go into the store, and all states of a model with temporal properties have to. The report says whether there was one.
\* count: total: 597 by code, 0 with TLC, entered 1 times, 0 initial states by code
EXTENDS Integers
VARIABLES x, f
Init == x = 0 /\ f = [d \in {0, 1} \X {0, 1} |-> 0]
Next == \/ x < 300 /\ x' = x + 1 /\ UNCHANGED f
        \/ x = 0 /\ f[<<0, 0>>] = 0 /\ f' = [e \in {0, 1} \X {0, 1} |-> IF e = <<0, 0>> THEN 1 ELSE f[e]] /\ UNCHANGED x
Spec == Init /\ [][Next]_<<x, f>> /\ WF_<<x, f>>(Next)
P == <>(x = 300)
====
