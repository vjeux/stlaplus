---- MODULE WithinAnOperatorInside ----
\* Two operators in place of the same constant, and the definitions of the instance ask each other.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Plus(x) == x + 1
Twice(x) == 2 * x
A == INSTANCE WithinOperatorInside WITH Op <- Plus
B == INSTANCE WithinOperatorInside WITH Op <- Twice
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!E(j), B!E(j)>> : j \in 1..3, i \in 1..3}>>
====
