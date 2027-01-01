---- MODULE NoneLeftAfterAnInvariant ----
\* workers: 8
\* The very last state is violated. The numbers at the end are a part of the end with `-Dstates=true`.
EXTENDS Integers, FiniteSets, TLC
CONSTANT N
VARIABLE f
Init == f = [a \in 1..N |-> 0]
Next == \/ \E a \in 1..N : f[a] = 0 /\ f' = [f EXCEPT ![a] = 1]
        \/ (\A c \in 1..N : f[c] = 1) /\ f' = f
Inv == \E b \in 1..N : f[b] = 0
====
