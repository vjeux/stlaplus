---- MODULE ValueThatTLCDidNotReachApplied ----
\* As in NumberThatTLCDidNotReach, c has no value here, and TLC asks nothing for its kind. Java's text names a variable of TLC's method, here the one for f in f[x].
EXTENDS Integers, Sequences
VARIABLES x, up
---- MODULE InValueThatTLCDidNotReachApplied ----
EXTENDS Integers, Sequences
CONSTANT c
VARIABLE v
THEOREM Th == v < 2 \/ c[v] = 1
====
INSTANCE InValueThatTLCDidNotReachApplied WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 4 /\ x' = x + 1 /\ up' = Th
====
