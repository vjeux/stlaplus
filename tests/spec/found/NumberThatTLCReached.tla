---- MODULE NumberThatTLCReached ----
\* With a name for the instance TLC comes to the number. Everything is as it should be.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, up
---- MODULE InNumberThatTLCReached ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLE v
THEOREM Th == <<c, 1>>[2] = 1
====
J == INSTANCE InNumberThatTLCReached WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 2 /\ x' = x + 1 /\ up' = J!Th
====
