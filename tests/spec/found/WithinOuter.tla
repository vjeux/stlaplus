---- MODULE WithinOuter ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT P
In == INSTANCE WithinOne WITH K <- P + 1
F(k) == IF k > 0 /\ k < 9 THEN <<P, In!D(k), In!E(k), {i \in 1..4 : i # P}>> ELSE <<>>
====
