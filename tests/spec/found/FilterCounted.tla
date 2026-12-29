---- MODULE FilterCounted ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* How many members a filter has that TLC keeps as it was written, in each state: some have none.
EXTENDS Integers, FiniteSets
VARIABLES i, c
Pairs == {<<x, y>> \in (0..20) \X (0..20) : x <= y}
Sum(k) == {<<u, v>> \in Pairs : u + v = k}
Init == i = 0 /\ c = 0
Next == i < 90 /\ i' = i + 1 /\ c' = Cardinality(Sum(i % 45))
Inv == c < 12
====
