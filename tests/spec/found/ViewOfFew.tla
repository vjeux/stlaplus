---- MODULE ViewOfFew ----
\* As ViewOfEmpty, but there are some states before all of them are the same.
EXTENDS Naturals
VARIABLES x, y, z
Init == x = 0 /\ y = [i \in 1..0 |-> i] /\ z = 0
Next == x < 700 /\ x' = x + 1 /\ y' = y /\ z' \in 0..2
View == IF x < 400 THEN <<x, y>> ELSE <<0, y>>
====
