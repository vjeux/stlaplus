---- MODULE WithinALoopInside ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<[i \in 1..3 |-> i + K], \E i \in 1..9 : i = K + k, CHOOSE i \in 1..9 : i >= K>> ELSE <<>>
E(k, l, m, n) == <<D(k), [i \in 1..3 |-> i + K], [i \in 1..3 |-> i + K]>>
====
