---- MODULE NumberThatTLCDidNotReachInAssume ----
\* The same in an ASSUME.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, up
---- MODULE InNumberThatTLCDidNotReachInAssume ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLE v
THEOREM Th == <<c, 1>>[2] = 1
====
INSTANCE InNumberThatTLCDidNotReachInAssume WITH v <- x, c <- 2
ASSUME Th
ASSUME \A q \in 1..2 : Th
Init == x = 0 /\ up = TRUE
Next == x < 2 /\ x' = x + 1 /\ up' = Th
====
