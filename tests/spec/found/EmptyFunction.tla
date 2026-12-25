---- MODULE EmptyFunction ----
EXTENDS Naturals
VARIABLES f, x
Init == f = [i \in 1..0 |-> 0] /\ x = 0
Next == x' = (x + 1) % 200 /\ f' = f
Inv == x < 90
====
