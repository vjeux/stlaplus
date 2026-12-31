---- MODULE OwnWayOfARecord ----
EXTENDS Integers, OwnWays
\* java: OwnWays
\* The same for the fields of a record. The evaluator went through them one after the other, so this was wrong without code, too.
VARIABLES n, s
Init == n = 0 /\ s = [k1 |-> 10, k2 |-> 20, k3 |-> 30]
Next == n' = (n + 1) % 60 /\ s' = IF n = 30 THEN Way(3) ELSE s
Inv == n < 40 \/ "k3" \in DOMAIN s
====
