---- MODULE WithinExtended ----
EXTENDS WithinOne
In == INSTANCE WithinOne WITH K <- K + 1
F(k, x) == LET J == INSTANCE WithinOne WITH K <- x IN IF k > 0 /\ k < 9 THEN <<E(k), J!E(k), E(k), In!E(k), J!E(k)>> ELSE <<>>
====
