---- MODULE NameOfAVariableElsewhere ----
\* The name of a variable stands for something else in another module: an operator with an argument, a name in a CHOOSE. TLC only looks at the name, so for it that is always about a state, and never about a step, whatever the argument is.
EXTENDS Naturals
VARIABLES x, v
I == INSTANCE NameOfAVariableElsewhereInst
Init == x = 0 /\ v = 0
Next == x < 3 /\ x' = x + 1 /\ v' \in {I!Least, v} /\ I!Step(v')
Inv == I!One + x < 9
====
