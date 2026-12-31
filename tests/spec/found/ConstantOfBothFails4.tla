---- MODULE ConstantOfBothFails4 ----
\* A constant has a value of its own, and an instance puts something in its place that prints or fails. The definitions are used in both ways, first with the value.
EXTENDS Integers, Sequences, TLC, ConstantOfBothFails4a
VARIABLES n, out
I == INSTANCE ConstantOfBothFails4a WITH c <- IF n > 0 THEN Head(<<>>) ELSE 2
Init == n = 0 /\ out = <<D(1), E(2, 3), F(4)>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<D(n), E(n, n), F(n), I!F(IF n > 0 THEN <<>>[1] ELSE 3), I!E(IF n > 0 THEN <<>>[1] ELSE 3, n), I!D(IF n > 0 THEN <<>>[1] ELSE 3)>>
====
