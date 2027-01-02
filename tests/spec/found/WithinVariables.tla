---- MODULE WithinVariables ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLE v
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<k, K, {i \in 1..6 : i # k /\ i # K}>> ELSE <<>>
R(k) == IF k > 0 /\ k < 9 THEN <<k, v, {i \in 1..6 : i # v}>> ELSE <<>>
====
