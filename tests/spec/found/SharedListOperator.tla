---- MODULE SharedListOperator ----
\* As SharedList: one condition gets to the set by another name, the other one by an operator of the LET.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Inv == LET s == {x \in SUBSET {1, 2} : Cardinality(x) > 7} f(x) == x \notin s g == <<s, 1>> IN (b = 1 => g[1] = {}) /\ (a = 2 => f(5))
====
