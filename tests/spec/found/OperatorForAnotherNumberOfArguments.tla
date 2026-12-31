---- MODULE OperatorForAnotherNumberOfArguments ----
\* The configuration puts Len, which takes one argument, in the place of an operator with two. TLC gives both to the method in Java, and that fails with a text of its own. The evaluator works out Len without a call, and must not do it here.
EXTENDS Integers, Sequences
VARIABLE n
Two(a, b) == a
Init == n = 0
Next == n < 3 /\ n' = n + 1
Inv == n < 2 \/ Two(<<1, 2>>, n) # <<>>
====
