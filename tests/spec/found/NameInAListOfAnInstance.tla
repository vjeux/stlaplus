---- MODULE NameInAListOfAnInstance ----
\* K has a value from the configuration here, and in the instance of the same module it is what stands in its place.
EXTENDS Integers, TLC, NameInAListOfAnInstanceM
VARIABLE x
I == INSTANCE NameInAListOfAnInstanceM WITH K <- x
J(a) == INSTANCE NameInAListOfAnInstanceM WITH K <- a + 1
Init == x = 0
Next == x < 4 /\ x' = x + 1
Inv == PrintT(<<x, [v \in 0..8 |-> <<Has(v), Not(v), I!Has(v), I!Not(v), J(3)!Has(v), J(x)!Not(v)>>]>>)
====
