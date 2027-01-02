---- MODULE WithinADeepRecursion ----
\* A definition of the instance calls itself, with a LET each time: so the chain of names gets longer with each call.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinDeep WITH K <- 2
B == INSTANCE WithinDeep WITH K <- 3
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<A!Down(150), B!Down(150), A!Down(150), B!Down(300)>>
====
