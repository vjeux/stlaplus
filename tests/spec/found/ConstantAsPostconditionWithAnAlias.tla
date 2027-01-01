---- MODULE ConstantAsPostconditionWithAnAlias ----
\* The same with an alias that prints: for the trace, and once more for the second one.
EXTENDS Integers, TLC
VARIABLE n
Init == n = 0
Next == n < 9 /\ n' = n + 1
Inv == n < 4
Post == TRUE
Al == [n |-> n, twice |-> Print(<<"at", n>>, 2 * n)]
====
