---- MODULE SameVariableTwiceInner ----
EXTENDS Naturals
VARIABLES a, b
A == a < 99 /\ a' = a + 1 /\ b' = 0
Live == []<>(ENABLED A)
====
