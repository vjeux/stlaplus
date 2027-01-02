---- MODULE WithinText2 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<k, ToString(K), K.a, {i \in 1..4 : i # K.z}>> ELSE <<>>
====
