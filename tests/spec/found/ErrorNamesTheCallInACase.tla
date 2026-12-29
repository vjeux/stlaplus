---- MODULE ErrorNamesTheCallInACase ----
\* The body of Num stands in its caller. The error has to name Num(x), as it stands in the specification, and its place, not what Num is made of.
EXTENDS Integers, Sequences, TLC
VARIABLE n
Num(x) == x + 1
Yes(x) == x >= 0
P(x) == CASE x > 9 -> TRUE [] Num(x) -> FALSE [] OTHER -> TRUE
Init == n = 0
Next == n < 3 /\ n' = n + 1
Inv == P(n)
====
