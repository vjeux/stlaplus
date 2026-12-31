---- MODULE OwnListOfArguments ----
EXTENDS Integers, OwnLists
\* java: OwnLists
\* The same for the arguments of a function, which TLC compares in their order.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
F == Claims(2)
Inv == n < 40 \/ F = [k \in 1..3 |-> 10 * k]
====
