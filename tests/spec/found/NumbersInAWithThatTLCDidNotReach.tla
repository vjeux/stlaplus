---- MODULE NumbersInAWithThatTLCDidNotReach ----
\* The same with a sum, which TLC would only work out if somebody asked for c.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, up
---- MODULE InNumbersInAWithThatTLCDidNotReach ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLE v
THEOREM Th == <<c, 1>>[2] = 1
====
INSTANCE InNumbersInAWithThatTLCDidNotReach WITH v <- x, c <- 1 + 2

Init == x = 0 /\ up = TRUE
Next == x < 2 /\ x' = x + 1 /\ up' = Th
====
