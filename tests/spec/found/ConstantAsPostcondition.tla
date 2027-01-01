---- MODULE ConstantAsPostcondition ----
\* TLC doesn't take a POSTCONDITION that is a constant. But it only looks at it when it has made the trace a second time, and so each step prints once more.
EXTENDS Integers, TLC
VARIABLE n
Init == n = 0
Next == n < 9 /\ n' = n + 1 /\ PrintT(<<"step", n>>)
Inv == n < 4
Post == TRUE
====
