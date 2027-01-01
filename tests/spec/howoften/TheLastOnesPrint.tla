---- MODULE TheLastOnesPrint ----
\* workers: 8
\* The last states print, and TLC's workers are through with all of them: 13 lines in each run. The numbers at the end are a part of the end with `-Dstates=true`.
EXTENDS Integers, FiniteSets, TLC
CONSTANT N
VARIABLE f
Init == f = [a \in 1..N |-> 0]
Next == \E a \in 1..N : f[a] = 0 /\ f' = [f EXCEPT ![a] = 1] /\ (Cardinality({b \in 1..N : f[b] = 1}) < N - 1 \/ PrintT(<<"at", a>>))
====
