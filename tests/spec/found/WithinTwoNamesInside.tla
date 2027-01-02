---- MODULE WithinTwoNamesInside ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS K, Q
D(k) == IF k > 0 /\ k < 9 THEN <<k, K, Q, {i \in 1..6 : i # k /\ i # K /\ i # Q}>> ELSE <<>>
E(k) == IF k > 0 /\ k < 9 THEN <<D(k), D(k), K>> ELSE <<>>
====
