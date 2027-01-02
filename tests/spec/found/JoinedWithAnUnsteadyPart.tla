---- MODULE JoinedWithAnUnsteadyPart ----
EXTENDS Integers
\* What is added is itself a union, and as it was written its members don't come in order. TLC lists the whole set for the fingerprint, but not this part, and whoever goes through the part can notice that. So the state has no number (Terms.added).
\* compiler: -Dstla.compile.first=0 -Dstla.compile.machine=2
VARIABLES n, v
Init == n = 0 /\ v = {1} \X {1, 2}
Next == n < 900 /\ n' = n + 1 /\ v' = IF n < 700 THEN v ELSE v \cup (({5} \X {n % 3}) \cup ({n % 4} \X {1, 2}))
====
