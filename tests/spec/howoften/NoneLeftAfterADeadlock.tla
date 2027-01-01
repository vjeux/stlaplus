---- MODULE NoneLeftAfterADeadlock ----
\* workers: 8
\* The very last state has no next one. TLC's other workers are through with everything by the time its trace is out, so it always says that no state is left. The numbers at the end are a part of the end with `-Dstates=true`.
EXTENDS Integers, FiniteSets, TLC
CONSTANT N
VARIABLE f
Init == f = [a \in 1..N |-> 0]
Next == \E a \in 1..N : f[a] = 0 /\ f' = [f EXCEPT ![a] = 1]
====
