---- MODULE StringThatTLCDidNotReach ----
\* The same with a string.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, up
---- MODULE InStringThatTLCDidNotReach ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLE v
THEOREM Th == <<c, 1>>[2] = 1
====
INSTANCE InStringThatTLCDidNotReach WITH v <- x, c <- "a"

Init == x = 0 /\ up = TRUE
Next == x < 2 /\ x' = x + 1 /\ up' = Th
====
