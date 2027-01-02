---- MODULE JoinedWithManyLevels ----
EXTENDS Integers
\* What is made of more than 1,000 others has no number, also if it is put together (Terms.join).
\* compiler: -Dstla.compile.first=0 -Dstla.compile.machine=2
VARIABLES n, v
Init == n = 0 /\ v = [a : {0}, b : {1}]
Next == n < 1100 /\ n' = n + 1 /\ v' = v \cup [a : {n % 7}, b : {1}]
====
