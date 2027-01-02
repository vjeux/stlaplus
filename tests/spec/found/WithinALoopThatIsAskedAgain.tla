---- MODULE WithinALoopThatIsAskedAgain ----
\* The loops stand in a definition that nobody asks: it has four arguments. What they read is a constant of the instance.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinALoopInside WITH K <- 2
B == INSTANCE WithinALoopInside WITH K <- 5
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!E(j, 0, 0, 0), B!E(j, 0, 0, 0)>> : j \in 1..3, i \in 1..3}>>
====
