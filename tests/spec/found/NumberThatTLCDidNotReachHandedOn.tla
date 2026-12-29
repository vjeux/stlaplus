---- MODULE NumberThatTLCDidNotReachHandedOn ----
\* The name of the theorem is c itself, and definitions with an argument hand it on.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, up
---- MODULE InNumberThatTLCDidNotReachHandedOn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLE v
THEOREM Th == c
====
INSTANCE InNumberThatTLCDidNotReachHandedOn WITH v <- x, c <- 2
F(k) == <<k, 1>>[2] = 1
G(k) == F(k) /\ F(k)
Init == x = 0 /\ up = TRUE
Next == x < 2 /\ x' = x + 1 /\ up' = F(Th) /\ G(Th)
====
