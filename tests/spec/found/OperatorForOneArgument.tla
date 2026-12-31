---- MODULE OperatorForOneArgument ----
\* The other way round: + in the place of an operator with one argument. There is no second one to work out.
EXTENDS Integers
VARIABLE n
One(a) == a
Init == n = 0
Next == n < 3 /\ n' = n + 1
Inv == n < 2 \/ One(n) >= 0
====
