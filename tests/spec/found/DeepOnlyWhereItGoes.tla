---- MODULE DeepOnlyWhereItGoes ----
\* The code gave up in the middle of a filter with two quantifiers, and each time the count of how deep it was stayed one higher. At last everything counted as too deep, and TLC had to do the whole action. No step may get lost by that, and none may be done twice.
EXTENDS Integers, FiniteSets, Sequences
VARIABLES v, a, s, t
Init == v = 0 /\ a = 0 /\ s = {1, 3} /\ t = {{1}, {2, 3}}
Next ==
  /\ v < 8
  /\ v' = v + 1
  /\ a' = Cardinality({x \in 1..56 : (\E b, c \in t, d, e \in SUBSET s : ~((IF 2 \in e THEN 3 ELSE v) + (IF 2 \in c THEN 3 ELSE v) + (IF 2 \in b THEN 3 ELSE v) + x + (IF 1 \in d THEN 1 ELSE 0) > 4))})
  /\ s' = s \cup {v % 7, 5}
  /\ t' = {{v % 3}, {1, v % 4}, s}
====
