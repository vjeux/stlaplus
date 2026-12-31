---- MODULE NumberThatTLCDidNotReachAdded ----
\* The same for +, whose method in Java gets nothing as its second argument, and for a sequence and an index.
EXTENDS Integers, Sequences
VARIABLES x, up
---- MODULE InNumberThatTLCDidNotReachAdded ----
EXTENDS Integers, Sequences
CONSTANT c
VARIABLE v
THEOREM Th == <<7, 8>>[v + 1] > 6 /\ (v < 1 \/ v + c > 0)
====
INSTANCE InNumberThatTLCDidNotReachAdded WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 4 /\ x' = x + 1 /\ up' = Th
====
