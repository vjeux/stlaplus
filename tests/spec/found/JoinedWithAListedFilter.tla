---- MODULE JoinedWithAListedFilter ----
EXTENDS Integers, FiniteSets
\* What is added is a filter of the specification, and TLC has listed it to count its members. As a part of the next set it only counts by these (Terms.counts).
\* compiler: -Dstla.compile.first=0 -Dstla.compile.machine=2
K == {1, 2} \X {1, 2, 3}
F == {y \in K : y[1] # y[2]}
VARIABLES n, v
Init == n = 0 /\ Cardinality(F) = 4 /\ v = {3} \X {1, 2}
Next == n < 900 /\ Cardinality(F) = 4 /\ n' = n + 1 /\ v' = IF n % 50 = 49 THEN {3} \X {1, n % 3} ELSE v \cup F
====
