---- MODULE WithinThatPrints ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
Says(k) == PrintT(<<"says", k, K>>)
D(k) == IF Says(k) THEN <<k, K, {i \in 1..6 : i # k /\ i # K}>> ELSE <<>>
E(k) == IF k > 0 /\ k < 9 THEN <<k, K, {i \in 1..6 : i # k /\ i # K}>> ELSE <<>>
====
