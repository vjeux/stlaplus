---- MODULE ValueThatTLCDidNotReachInADomain ----
\* As in NumberThatTLCDidNotReach, c has no value here, and TLC asks nothing for its kind. Java's text names a variable of TLC's method, here one that is looked for in DOMAIN.
EXTENDS Integers, Sequences
VARIABLES x, up
---- MODULE InValueThatTLCDidNotReachInADomain ----
EXTENDS Integers, Sequences
CONSTANT c
VARIABLE v
THEOREM Th == v < 2 \/ c \in DOMAIN <<1, 2>> \/ v \in DOMAIN c
====
INSTANCE InValueThatTLCDidNotReachInADomain WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 4 /\ x' = x + 1 /\ up' = Th
====
