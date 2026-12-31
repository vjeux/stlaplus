---- MODULE ValueThatTLCDidNotReachInDomainOf ----
\* As in NumberThatTLCDidNotReach, c has no value here, and TLC asks nothing for its kind. Java's text names a variable of TLC's method, here the one for f in DOMAIN f.
EXTENDS Integers, Sequences
VARIABLES x, up
---- MODULE InValueThatTLCDidNotReachInDomainOf ----
EXTENDS Integers, Sequences
CONSTANT c
VARIABLE v
THEOREM Th == v < 2 \/ (\E i \in DOMAIN c : i = v)
====
INSTANCE InValueThatTLCDidNotReachInDomainOf WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 4 /\ x' = x + 1 /\ up' = Th
====
