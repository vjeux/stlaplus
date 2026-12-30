---- MODULE FunctionOfItselfVeryDeep ----
\* The same, but it comes to its end, after 10, 150, 250 and 1,000 calls. Code does it up to 200 calls, and TLC what is deeper.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, a
G(k) == LET g[x \in 0..k] == IF x = 0 THEN 0 ELSE 1 + g[x - 1] IN g[k]
Init == n = 0 /\ a = 0
Next == n < 4 /\ n' = n + 1 /\ a' = G(<<10, 150, 250, 1000>>[n'])
====
