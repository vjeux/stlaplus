---- MODULE WithinText3 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<k, ToString(K), K[1], {i \in 1..4 : i # k}>> ELSE <<>>
====
