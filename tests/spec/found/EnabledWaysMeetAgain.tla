---- MODULE EnabledWaysMeetAgain ----
\* compiler: -Dstla.compile.way=1
\* Behind a condition with several ways through it, ENABLED has what is left of the action only once. The invariant prints the answers: a wrong one gives as many states as a right one.
EXTENDS Integers, TLC
VARIABLES x, y, o
Init == x \in 0..3 /\ y \in 0..2 /\ o = 0
Act == (x = 1 \/ y = 0) /\ (IF x > 1 THEN y < 2 ELSE x = y \/ x = 1) /\ (\E i \in 0..y : i = 1 \/ x = 0) /\ x' = 1
Next == o = 0 /\ o' = (IF ENABLED Act THEN 1 ELSE 2) /\ UNCHANGED <<x, y>>
Look == o = 0 \/ PrintT(<<x, y, o>>)
====
