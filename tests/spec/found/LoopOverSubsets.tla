---- MODULE LoopOverSubsets ----
\* A loop over the subsets of a set in the state, where the list has more subsets than there are now: {2} is only one of them if 2 is in s.
\* compiler: -Dstla.compile.way=3 -Dstla.compile.copied=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
Init == n = 0 /\ s = {1, 3} /\ a = 0
Next == n < 20 /\ n' = n + 1 /\ s' = {e \in 0..4 : (e + n) % 3 = 0} /\ a' = IF \E x \in SUBSET s : Cardinality(x) = 1 /\ 2 \in x THEN 1 ELSE 0
====
