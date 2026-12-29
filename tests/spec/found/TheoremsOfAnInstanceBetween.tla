---- MODULE TheoremsOfAnInstanceBetween ----
EXTENDS Integers, TLC
CONSTANT m
VARIABLE u
I == INSTANCE TheoremsOfAnInstanceIn WITH k <- m, v <- u + 1
P(p) == INSTANCE TheoremsOfAnInstanceIn WITH k <- m, v <- p + u
\* What the inner instance puts in place of v needs u.
In(a) == IF a > 50 THEN FALSE ELSE I!Low
Deep(a) == IF a > 50 THEN 0 ELSE LET b == a + 1 IN (IF I!Low THEN 1 ELSE 2) + (IF P(b)!Low THEN 10 ELSE 20) + (IF In(b) THEN 100 ELSE 200) + (IF b = 3 THEN 1 ELSE 2) + (IF b = 4 THEN 1 ELSE 2)
Two(a) == \A q, r \in {a, 1} : I!Low \/ (q + r > 0 /\ P(q)!Low)
Grows(a) == a >= 0 /\ I!Up /\ P(a)!Up
THEOREM Mine == I!Low \/ P(1)!Low
====
