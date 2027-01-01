---- MODULE DecimalInALambda ----
\* As NumberTooBig: TLC has no value for 1.5 either, and it also goes through an operator that is handed on.
EXTENDS Naturals, Sequences, Reals
VARIABLE x
A == SelectSeq(<<1, 2>>, LAMBDA y : y < 1.5)
B == 2.5
Init == x = 0
Next == x < 3 /\ x' = x + 1
====
