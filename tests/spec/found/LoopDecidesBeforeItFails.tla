---- MODULE LoopDecidesBeforeItFails ----
\* The same the other way round: x = 7 decides, and nobody comes to x = 50.
\* compiler: -Dstla.compile.way=3 -Dstla.compile.copied=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
Init == n = 0 /\ s = {1, 3} /\ a = 0
Next == n < 20 /\ n' = n + 1 /\ s' = {e \in 0..4 : (e + n) % 3 = 0} /\ a' = IF \E x \in 1..60 : IF x = 50 THEN 1 \div (n - n) = 1 ELSE x = 7 THEN 1 ELSE 0
====
