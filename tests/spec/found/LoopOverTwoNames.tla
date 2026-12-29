---- MODULE LoopOverTwoNames ----
\* TLC takes the first name fastest. So it divides by 0 for y = 3 and x = 7 before it comes to y = 5 and x = 2.
\* compiler: -Dstla.compile.way=3 -Dstla.compile.copied=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
Init == n = 0 /\ s = {1, 3} /\ a = 0
Next == n < 20 /\ n' = n + 1 /\ s' = {e \in 0..4 : (e + n) % 3 = 0} /\ a' = IF n > 12 /\ (\E x \in 1..20, y \in 1..20 : IF y = 3 /\ x = 7 THEN 1 \div (n - 15) = 1 ELSE x = 2 /\ y = 5) THEN 1 ELSE 0
====
