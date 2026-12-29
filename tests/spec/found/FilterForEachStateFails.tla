---- MODULE FilterForEachStateFails ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* The condition fails for one member as soon as i is 50.
EXTENDS Integers
VARIABLES i, b
Init == i = 0 /\ b = {}
Next == i < 60 /\ i' = i + 1 /\ b' = {p \in (0..30) \X (0..30) : p[1] + p[2] = i /\ (i < 50 \/ 100 \div (p[1] - 30) < 0)}
====
