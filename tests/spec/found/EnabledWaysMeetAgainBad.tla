---- MODULE EnabledWaysMeetAgainBad ----
\* compiler: -Dstla.compile.way=1
\* The first part of \/ is TRUE, but it leads to no next state where y is 0. So TLC goes to the second part there, and that fails for x = 2. For y = 1 it never comes to it.
EXTENDS Integers, TLC
VARIABLES x, y, o
f == [i \in 0..2 |-> i]
Init == x \in 0..2 /\ y \in 0..1 /\ o = 0
Act == (x < 3 \/ f[x + 1] = 1) /\ y = 1 /\ x' = 1
Next == o = 0 /\ o' = (IF ENABLED Act THEN 1 ELSE 2) /\ UNCHANGED <<x, y>>
Look == o = 0 \/ PrintT(<<x, y, o>>)
====
