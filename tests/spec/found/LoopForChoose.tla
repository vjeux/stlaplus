---- MODULE LoopForChoose ----
\* CHOOSE takes the first one, and that is another one in each state.
\* compiler: -Dstla.compile.way=3 -Dstla.compile.copied=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
Init == n = 0 /\ s = {1, 3} /\ a = 0
Next == n < 20 /\ n' = n + 1 /\ s' = {e \in 0..4 : (e + n) % 3 = 0} /\ a' = CHOOSE x \in 1..60 : x % 7 = n % 7 /\ x > n
====
