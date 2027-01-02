---- MODULE WithinOne ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<k, K, {i \in 1..6 : i # k /\ i # K}>> ELSE <<>>
E(k) == IF k > 0 /\ k < 9 THEN <<D(k), D(k), K>> ELSE <<>>
====
