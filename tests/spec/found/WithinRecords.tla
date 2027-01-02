---- MODULE WithinRecords ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<k, ToString(K), K.a, {i \in 1..4 : i # K.z}>> ELSE <<>>
E(k) == IF k > 0 /\ k < 9 THEN <<D(k), D(k), {i \in 1..4 : i # k}>> ELSE <<>>
====
