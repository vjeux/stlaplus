---- MODULE ConstantOfBothFails5 ----
\* A constant has a value of its own, and an instance puts something in its place that prints or fails. The definitions are used in both ways, first with the value.
EXTENDS Integers, Sequences, TLC, ConstantOfBothFails5a
VARIABLES n, out
I == INSTANCE ConstantOfBothFails5a WITH c <- Print("c", n) + 1
Init == n = 0 /\ out = <<D(1), E(2, 3), F(4)>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<D(n), E(n, n), F(n), I!F(IF n > 0 THEN <<>>[1] ELSE Print("y", 3)), I!E(IF n > 0 THEN <<>>[1] ELSE Print("y", 3), n), I!D(IF n > 0 THEN <<>>[1] ELSE Print("y", 3))>>
====
