---- MODULE WithinSame ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
In == INSTANCE WithinOne WITH K <- K + 1
F(k) == IF k > 0 /\ k < 9 THEN <<K, In!D(k), In!E(k), {i \in 1..4 : i # K}>> ELSE <<>>
====
