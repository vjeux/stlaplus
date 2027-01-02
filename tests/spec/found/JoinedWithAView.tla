---- MODULE JoinedWithAView ----
EXTENDS Integers
\* TLC only lists what is in the view, so v has no list, and no number either (Questions.join).
\* compiler: -Dstla.compile.first=0 -Dstla.compile.machine=2
VARIABLES n, x, v
Init == n = 0 /\ x \in 1..40 /\ v = {IF x < 20 THEN 1 ELSE 9} \X {1, 2}
Next == n < 2 /\ n' = n + 1 /\ x' = x /\ v' = v \cup ({5 + n} \X {1, 2})
Look == <<n, x>>
====
