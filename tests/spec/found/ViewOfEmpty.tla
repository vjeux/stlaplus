---- MODULE ViewOfEmpty ----
\* The variable in the view always has the same value, one without parts.
EXTENDS Naturals
VARIABLES x, y, z
Init == x \in 0..500 /\ y = <<>> /\ z = 0
Next == x < 700 /\ x' = x + 1 /\ y' = y /\ z' \in 0..2
View == y
====
