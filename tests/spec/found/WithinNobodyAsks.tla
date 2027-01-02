---- MODULE WithinNobodyAsks ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS K, Q
D(k) == IF k > 0 /\ k < 9 THEN <<k, K, {i \in 1..6 : i # k /\ i # K}>> ELSE <<Q>>
====
