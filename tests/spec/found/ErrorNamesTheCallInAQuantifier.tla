---- MODULE ErrorNamesTheCallInAQuantifier ----
\* The body of Num stands in its caller. The error has to name Num(x), as it stands in the specification, and its place, not what Num is made of.
EXTENDS Integers, Sequences, TLC
VARIABLE n
Num(x) == x + 1
Yes(x) == x >= 0
P(x) == \A y \in {x} : Yes(y) /\ \E z \in {y} : Num(z)
Init == n = 0
Next == n < 3 /\ n' = n + 1
Inv == P(n)
====
