---- MODULE RecursionThatSeesItsCaller ----
\* Because of the RECURSIVE name in the LET, TLC keeps the names of whoever calls F. So n is there several times, and the last one counts.
EXTENDS Integers, TLC
VARIABLE x
RECURSIVE F(_)
F(n) == IF n = 0 THEN 0 ELSE n + F(n - 1) + (LET RECURSIVE z z == n IN z)
RECURSIVE G(_)
G(n) == IF n = 0 \/ ~(n # 1) THEN (LET RECURSIVE z z == 1 IN z) ELSE G(n - 1) + (IF n = 3 THEN 100 ELSE n)
Init == x = 0
Next == x < 5 /\ x' = x + 1
Inv == PrintT(<<x, F(x), G(x)>>)
====
