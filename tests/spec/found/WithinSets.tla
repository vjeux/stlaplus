---- MODULE WithinSets ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<k, ToString(K), ToString({<<x, k>> : x \in K})>> ELSE <<>>
E(k) == IF k > 0 /\ k < 9 THEN <<D(k), D(k), {i \in 1..4 : i # k}>> ELSE <<>>
====
