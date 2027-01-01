---- MODULE NumberTooBigInALet ----
\* As NumberTooBig. The first one that TLC comes to stands in the definition of a LET.
EXTENDS Naturals
VARIABLE x
A == LET b == 3000000004 IN <<3000000005, b>>
Init == x = 0
Next == x < 3 /\ x' = x + 1
====
