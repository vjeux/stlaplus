---- MODULE NumberThatTLCDidNotReach ----
\* TLC gives each number and string in the text its value when it goes through the modules, and it doesn't come to those in WITH if the instance has a theorem and no definition. So c is null here, which TLC doesn't notice: nobody looks at it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, up
---- MODULE InNumberThatTLCDidNotReach ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT c
VARIABLE v
THEOREM Th == <<c, 1>>[2] = 1
====
INSTANCE InNumberThatTLCDidNotReach WITH v <- x, c <- 2

Init == x = 0 /\ up = TRUE
Next == x < 2 /\ x' = x + 1 /\ up' = Th
====
