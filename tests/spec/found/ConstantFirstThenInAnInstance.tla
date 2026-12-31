---- MODULE ConstantFirstThenInAnInstance ----
\* The same expressions of one module: first K has its value from the configuration there, and then an instance puts something else in its place. Whoever keeps the value in the expression has to look again.
EXTENDS Integers, TLC, ConstantFirstThenInAnInstanceM
VARIABLE x
I == INSTANCE ConstantFirstThenInAnInstanceM WITH K <- x, Op <- LAMBDA a, b : a - b
J(k) == INSTANCE ConstantFirstThenInAnInstanceM WITH K <- k + 1, Op <- LAMBDA a, b : b
Mine(a, b) == a * b
Init == x = 0
Next == x < 4 /\ x' = x + 1
Inv == PrintT(<<x, All(x), I!All(x), All(x + 1), J(x)!All(3), J(0)!All(x), All(2)>>)
====
