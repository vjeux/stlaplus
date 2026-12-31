---- MODULE AndWithoutACondition ----
\* What TLC says if the first part of P /\ Q is neither TRUE nor FALSE, in a definition that an invariant asks.
EXTENDS Integers, TLC
VARIABLE x
Q(v) == IF v = 3 THEN v ELSE v = 1
Or(v) == Q(v) /\ v < 9
Init == x = 0
Next == x < 5 /\ x' = x + 1
Inv == PrintT(<<x, Or(x)>>)
====
