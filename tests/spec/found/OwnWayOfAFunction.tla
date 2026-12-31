---- MODULE OwnWayOfAFunction ----
EXTENDS Integers, OwnWays
\* java: OwnWays
\* The same for the arguments of a function.
VARIABLES n, s
Init == n = 0 /\ s = [k \in 1..3 |-> 10 * k]
Next == n' = (n + 1) % 60 /\ s' = IF n = 30 THEN Way(4) ELSE s
Inv == n < 40 \/ 3 \in DOMAIN s
====
