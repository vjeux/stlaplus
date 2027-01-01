---- MODULE NoneLeftAfterAStep ----
\* workers: 8
\* The only step out of the very last state is violated. The numbers at the end are a part of the end with `-Dstates=true`.
EXTENDS Integers, FiniteSets, TLC
CONSTANT N
VARIABLE f
Init == f = [a \in 1..N |-> 0]
vars == <<f>>
Next == \/ \E a \in 1..N : f[a] = 0 /\ f' = [f EXCEPT ![a] = 1]
        \/ (\A c \in 1..N : f[c] = 1) /\ f' = [d \in 1..N |-> 0]
P == [][~ \A b \in 1..N : f[b] = 1]_vars
====
