---- MODULE LoopFailsBeforeItDecides ----
\* TLC divides by 0 for x = 7 before it comes to x = 50. A loop that began at the other end would have an answer.
\* compiler: -Dstla.compile.way=3 -Dstla.compile.copied=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
Init == n = 0 /\ s = {1, 3} /\ a = 0
Next == n < 20 /\ n' = n + 1 /\ s' = {e \in 0..4 : (e + n) % 3 = 0} /\ a' = IF n > 12 /\ (\E x \in 1..60 : IF x = 7 THEN 1 \div (n - 15) = 1 ELSE x = 50) THEN 1 ELSE 0
====
