---- MODULE WithinOuterName ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT P
In == INSTANCE WithinOne WITH K <- P
F(k) == IF k > 0 /\ k < 9 THEN <<P, In!E(k), In!E(k), {i \in 1..4 : i # P}>> ELSE <<>>
G(k, x) == LET J == INSTANCE WithinOne WITH K <- x IN IF k > 0 /\ k < 9 THEN <<J!E(k), In!E(k), J!E(k)>> ELSE <<>>
====
