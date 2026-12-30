---- MODULE PickedWithEnabled ----
\* ENABLED in the condition makes a name forget its value, but not another one that stands for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
D(q, r) == q >= 0 /\ r /\ q >= 0
F(n) == {f \in [0..1 -> 0..2] : LET z == Print(<<"z", x, f[0]>>, f[0]) IN D(z, ENABLED (x' = 5 /\ z >= 0)) /\ f[1] = n}
G(n) == {f \in [0..1 -> 0..2] : D(n, ENABLED (x' = 5 /\ n >= 0)) /\ f[1] = 0}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<Cardinality(F(0)), Cardinality(G(Print(<<"n", x>>, x)))>>
====
