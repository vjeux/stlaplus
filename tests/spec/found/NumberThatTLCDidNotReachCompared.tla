---- MODULE NumberThatTLCDidNotReachCompared ----
\* As in NumberThatTLCDidNotReach, c has no value here. TLC asks nothing for its method `equals`, and Java says so. Whoever compares numbers and strings without that method has to say the same.
EXTENDS Integers
VARIABLES x, up
---- MODULE InNumberThatTLCDidNotReachCompared ----
EXTENDS Integers
CONSTANT c
VARIABLE v
THEOREM Th == v < 2 \/ c = 1
====
INSTANCE InNumberThatTLCDidNotReachCompared WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 4 /\ x' = x + 1 /\ up' = Th
====
