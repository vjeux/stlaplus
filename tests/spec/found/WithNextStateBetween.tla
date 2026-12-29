---- MODULE WithNextStateBetween ----
EXTENDS Integers
VARIABLE u
In(q) == INSTANCE WithNextStateIn WITH v <- q
Told(b) == b >= 0 /\ In(b)!Up(0)
Far(b) == IF b < 0 THEN 0 ELSE In(b + u)!Later(b)
====
