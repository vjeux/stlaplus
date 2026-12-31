---- MODULE OwnWayWorkedOut ----
EXTENDS Integers, OwnWays
\* java: OwnWays
\* The flag for a sorted set is `k.val > 0`. A look at the class for the word `true` didn't find that, and a broken invariant wasn't found.
VARIABLES n, s
Init == n = 0 /\ s = {1, 2, 3}
Next == n' = (n + 1) % 60 /\ s' = IF n = 30 THEN Way(1) ELSE s
Inv == n < 40 \/ 3 \in s
====
