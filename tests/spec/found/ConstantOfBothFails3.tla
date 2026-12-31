---- MODULE ConstantOfBothFails3 ----
\* A constant has a value of its own, and an instance puts something in its place that prints or fails. The definitions are used in both ways, first with the value.
EXTENDS Integers, Sequences, TLC, ConstantOfBothFails3a
VARIABLES n, out
I == INSTANCE ConstantOfBothFails3a WITH c <- Head(<<>>)
Init == n = 0 /\ out = <<D(1), E(2, 3), F(4)>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<D(n), E(n, n), F(n), I!F(Print("y", 1)), I!E(Print("y", 1), n), I!D(Print("y", 1))>>
====
