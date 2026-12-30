---- MODULE ViewPrints ----
\* The view prints, so it matters how often it is worked out: once for each state that TLC makes, also for those that it knows.
EXTENDS Integers, TLC
VARIABLES x, y
Init == x = 0 /\ y \in 0..2
Next == x < 9 /\ x' = x + 1 /\ y' = y
Vw == IF PrintT(<<"v", x>>) THEN <<x, y>> ELSE <<x>>
====
