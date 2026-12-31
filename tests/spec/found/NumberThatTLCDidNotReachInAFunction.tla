---- MODULE NumberThatTLCDidNotReachInAFunction ----
\* As in NumberThatTLCDidNotReach, c has no value here. TLC takes that for an argument outside of the domain of a function on an interval, and says so. In a sequence it takes nothing for an element.
EXTENDS Integers, Sequences
VARIABLES x, up
---- MODULE InNumberThatTLCDidNotReachInAFunction ----
EXTENDS Integers, Sequences
CONSTANT c
VARIABLE v
THEOREM Th == Len(<<<<c, 1>>[v - v + 1]>>) = 1 /\ (v < 2 \/ \A f \in {[i \in 0..2 |-> c]} : Len(<<f[v - 1]>>) = 1)
====
INSTANCE InNumberThatTLCDidNotReachInAFunction WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 4 /\ x' = x + 1 /\ up' = Th
====
