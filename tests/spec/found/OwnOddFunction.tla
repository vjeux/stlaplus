---- MODULE OwnOddFunction ----
EXTENDS Integers, OwnOdds
\* java: OwnOdds
\* A function with fewer values than arguments: TLC fails while it sorts them. They are in order already, so nobody sorted them here, and nothing failed.
VARIABLE n
F == Odd(1)
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ F = F
====
