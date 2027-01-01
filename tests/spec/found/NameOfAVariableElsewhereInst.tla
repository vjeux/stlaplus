---- MODULE NameOfAVariableElsewhereInst ----
EXTENDS Naturals
x(a) == a
Step(b) == x(b) \in 0..3
Least == CHOOSE v \in {2, 1} : v < 2
One == x(1)
Later == x(1)'
Soon(b) == x(b') \in 0..3
====
