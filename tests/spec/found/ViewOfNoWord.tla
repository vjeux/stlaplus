---- MODULE ViewOfNoWord ----
\* The view is a function without arguments: its form has no words at all, so there is nothing to compare.
EXTENDS Naturals
VARIABLES x, y, z
Init == x \in 0..500 /\ y = [i \in {} |-> 0] /\ z = 0
Next == x < 700 /\ x' = x + 1 /\ y' = y /\ z' \in 0..2
Look == y
====
