---- MODULE M ----
EXTENDS Naturals, TLC
VARIABLES x, y
Init == x = 0 /\ y \in 0..1
Next == x < 4 /\ x' = x + 1 /\ y' = y
Spec == Init /\ [][Next]_<<x, y>> /\ WF_x(Next)
Inv == x < 4
Ok == x < 9
Live == <>(x = 4)
Bad == <>(x = 7)
V == x
P == TLCSet(1, 2)
====
