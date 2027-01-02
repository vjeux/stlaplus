---- MODULE FoldInAViewLost ----
EXTENDS Integers, FiniteSets, FiniteSetsExt
VARIABLES n, i, t
\* A set with a member on both sides: in the view it counts twice until the invariant has listed the set. Then the first 12 states look like the last 12, which have another view.
Look == <<n, IF n = 0 \/ i <= 350 THEN i ELSE i - 350, FoldSet(LAMBDA x, y : x.b + y, 0, t)>>
Init == n = 0 /\ i \in 1..380 /\ t = {}
Next == n = 0 /\ n' = 1 /\ i' = i /\ t' = IF i <= 12 THEN [a : {2, 0}, b : {1}] \cup [a : {0}, b : {0, 1}] ELSE {[a |-> 0, b |-> 0], [a |-> 0, b |-> 1], [a |-> 2, b |-> 1]}
Small == Cardinality(t) < 9
Inv == ~(n = 1 /\ i = 355)
====
