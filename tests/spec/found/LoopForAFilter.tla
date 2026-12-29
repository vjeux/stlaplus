---- MODULE LoopForAFilter ----
\* The members of a filter come from the bits of another set, and not one after the other from its list.
\* compiler: -Dstla.compile.way=3 -Dstla.compile.copied=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
Init == n = 0 /\ s = {1, 3} /\ a = 0
Next == n < 20 /\ n' = n + 1 /\ s' = {e \in 0..4 : (e + n) % 3 = 0} /\ a' = Cardinality({x \in {e \in 0..90 : e % 3 # n % 3} : x % 5 # 1 /\ x > n}) + (IF 85 \in {x \in {e \in 0..90 : e % 3 # n % 3} : x % 5 = n % 5} THEN 100 ELSE 0)
====
