---- MODULE JoinedWithAFilterWithoutAList ----
EXTENDS Integers
\* What is added is a filter. TLC lists the whole set for the fingerprint and not this part, and a filter without a list goes by its condition. So the state has no number (Questions.Join.part).
\* compiler: -Dstla.compile.first=0 -Dstla.compile.machine=2
VARIABLES n, v
Init == n = 0 /\ v = {1} \X {1, 2}
Next == \E p \in 1..2 : n < 900 /\ n' = n + 1 /\ v' = IF n < 700 THEN v ELSE v \cup {y \in {p} \X {p, 3} : y # <<p, 1>>}
====
