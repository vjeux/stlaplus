---- MODULE ErrorNamesTheFunction ----
\* The text of the error says that f is a function as it was written, not one with a list. An invariant prints, so nothing can be worked out again for that text.
EXTENDS Integers, TLC
VARIABLES x, f
Init == x = 0 /\ f = [p \in (1..2) \X (1..2) |-> p[1] + x]
Next == x < 6 /\ x' = x + 1 /\ f' = [p \in (1..2) \X (1..2) |-> p[1] + x]
Spec == Init /\ [][Next]_<<x, f>>
Pr == [][x = 4 => f + 1 = 2]_<<x, f>>
Inv == PrintT(<<"p", x>>)
====
