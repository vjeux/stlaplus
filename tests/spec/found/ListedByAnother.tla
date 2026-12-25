---- MODULE ListedByAnother ----
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, v, f
F1 == UNION {[1..2 -> {5}], [1..2 -> {1, 5}]}
Rec[i \in 0..3] == i
Init == n = 0 /\ v = {} /\ f = [i \in 1..2 |-> 1]
A0 == n < 8 /\ n' = n + 1 /\ v' = {} /\ (IF Cardinality(F1) < 3 THEN f' = f ELSE f' = [i \in 1..2 |-> i])
A1 == n < 8 /\ n' = n + 1 /\ v' = {1} /\ f' \in F1 /\ PrintT(<<n>>)
Next == A0 \/ A1
====
