---- MODULE AndWithoutAConditionBehind ----
\* What TLC says if the second part of P /\ Q is neither TRUE nor FALSE, in a definition that an invariant asks.
EXTENDS Integers, TLC
VARIABLE x
Q(v) == IF v = 3 THEN v ELSE v = 1
Or(v) == v < 9 /\ Q(v)
Init == x = 0
Next == x < 5 /\ x' = x + 1
Inv == PrintT(<<x, Or(x)>>)
====
