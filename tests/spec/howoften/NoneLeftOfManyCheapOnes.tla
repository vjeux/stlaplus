---- MODULE NoneLeftOfManyCheapOnes ----
\* workers: 8
\* 3,000 states on the last level that take next to nothing, and one of them is violated: TLC is through with all others while it prints the trace. The numbers at the end are a part of the end with `-Dstates=true`.
EXTENDS Integers, FiniteSets, TLC
CONSTANT N
VARIABLE f
Init == f = 0
Next == (f = 0 /\ \E d \in 1..N : f' = d) \/ (f > 0 /\ f < 1000000 /\ f' = f + 1000000)
Inv == f # 1000000 + N - 900
====
