---- MODULE FoldInAViewTwice ----
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, t
\* Two states with the same members in `t`, which TLC tells apart: in one of them a member stands on both sides.
Look == <<n, FoldSet(LAMBDA x, y : x.b + y, 0, t)>>
Init == n = 0 /\ t = {}
Next == n < 600 /\ n' = n + 1 /\ (t' = [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}] \/ t' = [a : {0}, b : {0, 1}] \cup {[a |-> 2, b |-> 1]})
Small == Cardinality(t) < 9
====
