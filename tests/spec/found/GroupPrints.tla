---- MODULE GroupPrints ----
\* TLC has to do some members of a group: they print. The others go by code, and what is printed comes in TLC's order.
EXTENDS Naturals, TLC
VARIABLES x, y
Init == x = 0 /\ y = 0
Step(i) == /\ i > x /\ (i % 13 = 5 /\ y = 1 => PrintT(<<"step", x, i>>)) /\ x' = i /\ y' = 1 - y
Next == \E i \in 1..30 : Step(i)
====
