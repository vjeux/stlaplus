---- MODULE FilterWithManyMembers ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* A filter with 16,382 to 16,385 members in a state. With more than 16,384 there is no number for it, and TLC does the state. To see that, somebody counts the members and keeps them for the fingerprint: none may be missing there, and none may come twice.
EXTENDS Integers, FiniteSets
VARIABLES i, b, c
S == (0..199) \X (0..199)
Init == i = 0 /\ b = {} /\ c = 0
Next == i < 14 /\ i' = i + 1 /\ b' = {p \in S : p[1] * 200 + p[2] < 16382 + (i % 4)} /\ c' = Cardinality(b) + (IF <<81, 183>> \in b THEN 100000 ELSE 0)
====
