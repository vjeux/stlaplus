---- MODULE JoinedWithAFilter ----
EXTENDS Integers
\* The state has a filter. As a part of the next one it only counts by its members (Terms.counts).
\* compiler: -Dstla.compile.first=0 -Dstla.compile.machine=2
K == {1, 2} \X {1, 2, 3}
VARIABLES n, x, v
Init == n = 0 /\ x \in 1..2 /\ v = IF x = 1 THEN {2} \X {1, 2} ELSE {y \in K : y[1] # y[2]}
Next == n < 900 /\ n' = n + 1 /\ x' = x /\ v' = IF n % 50 = 49 THEN (IF x = 1 THEN {2} \X {1, 2} ELSE {y \in K : y[1] # y[2]}) ELSE v \cup ({3} \X {n % 3, 7})
====
