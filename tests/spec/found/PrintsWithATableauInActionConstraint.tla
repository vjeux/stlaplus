---- MODULE PrintsWithATableauInActionConstraint ----
\* Such a property has a tableau, and TLC makes the next states of a state again when that gets another node of it later. So this prints more often than there are steps.
EXTENDS Integers, TLC
VARIABLES x, y
Say == PrintT(<<"c", x, y>>)
Init == x = 0 /\ y \in 0..2
Next == \/ x < 9 /\ x' = x + 1 /\ y' = y
        \/ x = 9 /\ x' = 3 /\ y' = y
Live == [](x = 2 => <>(x = 7))
====
