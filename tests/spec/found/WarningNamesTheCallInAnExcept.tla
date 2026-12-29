---- MODULE WarningNamesTheCallInAnExcept ----
\* The body of Rec stands in its caller. The warning has to name Rec(x), as it stands in the specification, and not what Rec is made of.
\* warnings
EXTENDS Integers, Sequences, TLC
VARIABLE n
Num(x) == x + 1
Yes(x) == x >= 0
Rec(x) == [ra |-> x]
Tup(x) == <<x, x>>
P(x) == ([Rec(x) EXCEPT !.rb = 1].ra = x) /\ ([Tup(x) EXCEPT ![3] = 2][1] = x)
Init == n = 0
Next == n < 3 /\ n' = n + 1
Inv == P(n)
====
