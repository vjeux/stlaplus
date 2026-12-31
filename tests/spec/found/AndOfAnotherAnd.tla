---- MODULE AndOfAnotherAnd ----
\* The parts of a condition are conditions themselves, and the text names the one that has no value of that kind.
EXTENDS Integers, TLC
VARIABLE x
Q(v) == IF v = 3 THEN v ELSE v = 1
Or(v) == IF ~((v = 7 \/ (v < 9 /\ Q(v))) /\ v \in {1, 2}) THEN 1 ELSE 2
Init == x = 0
Next == x < 5 /\ x' = x + 1
Inv == PrintT(<<x, Or(x)>>)
====
