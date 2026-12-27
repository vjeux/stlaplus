---- MODULE SharedListArgument ----
\* As SharedList, for the argument of an operator, in an invariant that is not the first one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
First == a < 9
P(s) == (b = 1 => s = {}) /\ (a = 2 => 5 \notin s)
Q(s) == P(s)
Inv == Q({x \in SUBSET {1, 2} : Cardinality(x) > 7})
====
