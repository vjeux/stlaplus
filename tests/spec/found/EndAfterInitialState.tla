---- MODULE EndAfterInitialState ----
\* The error comes from a next state of an initial state, one of many: the way to it is one record long.
EXTENDS Naturals
VARIABLES x, y
Init == x \in 0..200 /\ y \in 0..20
Next == y' = (y + 1) % 21 /\ x' = x + 1
Inv == ~(x = 201 /\ y = 9)
====
