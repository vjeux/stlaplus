---- MODULE RecursionThroughAnInstance ----
\* As RecursionThroughAnother, but the definitions stand in a module that comes in twice, once with a constant and once with a parameter.
EXTENDS Integers
VARIABLE x
I == INSTANCE RecursionThroughAnInstanceM WITH m <- 10
J(m) == INSTANCE RecursionThroughAnInstanceM
Init == x = 0
Next == x < 40 /\ x' = x + 1
Inv == I!C(2, x) = 10 * x /\ J(x)!C(2, 3) = 3 * x
====
