---- MODULE ValueThatTLCDidNotReachInACase ----
\* As in NumberThatTLCDidNotReach, c has no value here, and TLC asks nothing for its kind. Java's text names a variable of TLC's method, here one that each condition of a CASE compares.
EXTENDS Integers, Sequences
VARIABLES x, up
---- MODULE InValueThatTLCDidNotReachInACase ----
EXTENDS Integers, Sequences
CONSTANT c
VARIABLE v
THEOREM Th == v < 2 \/ (CASE c = "a" -> TRUE [] c = "b" -> FALSE)
====
INSTANCE InValueThatTLCDidNotReachInACase WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 4 /\ x' = x + 1 /\ up' = Th
====
