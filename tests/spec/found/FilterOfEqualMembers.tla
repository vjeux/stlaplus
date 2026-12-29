---- MODULE FilterOfEqualMembers ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* TLC keeps this union as it was written, so it goes through [z \in {1, 2} |-> 1] and also through the same function out of [1..2 -> 0..3]. Only the second one can't be compared with a function over model values. So TLC fails when i is 44, although an equal member has passed.
EXTENDS Integers, FiniteSets
CONSTANTS m1, m2
VARIABLES i, b, c
S == {[z \in {1, 2} |-> 1]} \cup [1..2 -> 0..3]
F == {p \in S : p[1] + p[2] = i % 7 /\ (i < 38 \/ p[1] # 1 \/ p[2] # 1 \/ p # [z \in {m1, m2} |-> 1])}
Init == i = 0 /\ b = {} /\ c = 0
Next == i < 60 /\ i' = i + 1 /\ b' = F /\ c' = Cardinality(F)
====
