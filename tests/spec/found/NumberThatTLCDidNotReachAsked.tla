---- MODULE NumberThatTLCDidNotReachAsked ----
\* The same where somebody looks at it: an error, in TLC's words.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, up
---- MODULE InNumberThatTLCDidNotReachAsked ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLE v
THEOREM Th == c > 0
====
INSTANCE InNumberThatTLCDidNotReachAsked WITH v <- x, c <- 2
Init == x = 0 /\ up = TRUE
Next == x < 2 /\ x' = x + 1 /\ up' = Th
====
