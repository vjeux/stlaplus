---- MODULE OwnWayFilled ----
EXTENDS Integers, OwnWays
\* java: OwnWays
\* The same for a set that was empty and got its members later.
VARIABLES n, s
Init == n = 0 /\ s = {1, 2, 3}
Next == n' = (n + 1) % 60 /\ s' = IF n = 30 THEN Way(2) ELSE s
Inv == n < 40 \/ 3 \in s
====
