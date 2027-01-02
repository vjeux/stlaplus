---- MODULE JoinedWithManyMembers ----
EXTENDS Integers
\* What has more than 16,384 members has no number, also if it is put together (Terms.join).
\* compiler: -Dstla.compile.first=0 -Dstla.compile.machine=2
VARIABLES n, v
Init == n = 0 /\ v = {0} \X (1..1000)
Next == n < 20 /\ n' = n + 1 /\ v' = v \cup ({n + 1} \X (1..1000))
====
