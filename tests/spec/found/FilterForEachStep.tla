---- MODULE FilterForEachStep ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* A filter over a constant set that TLC keeps as it was written, in each next state: it stands in the state, goes through a quantifier, and its members are counted.
EXTENDS Integers, FiniteSets
VARIABLES i, b, c
Pairs == {<<x, y>> \in (0..20) \X (0..20) : x <= y}
Sum(k) == {<<u, v>> \in Pairs : u + v = k}
Init == i = 0 /\ b = {} /\ c = 0
Next == /\ i < 90
        /\ i' = i + 1
        /\ b' = Sum(i % 45)
        /\ c' = Cardinality(Sum((i * 7) % 45)) + (IF \E p \in Sum((i * 3) % 45) : p[2] - p[1] = 4 THEN 100 ELSE 0)
Inv == Cardinality(b) < 12
====
