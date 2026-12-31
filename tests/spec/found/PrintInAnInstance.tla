---- MODULE PrintInAnInstance ----
\* An argument that prints, in the call of a definition that an instance has, and in definitions around it.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
J(p) == INSTANCE PrintInAnInstancea WITH K <- 3, v <- p
Two == INSTANCE PrintInAnInstancea WITH K <- 2, v <- n
A == Two!First(TLCEval(Print(33, 2)), 5)
B == Two!Both(TLCEval(Print(34, 2)), Print(35, 1))
C(x) == Two!First(Print(36, x), Two!First(TLCEval(Print(37, 2)), x))
D == J(n)!First(TLCEval(Print(38, 2)), 1) + Two!First(Print(39, 2), 1)
Init == n = 0 /\ out = 0
Next == n < 3 /\ n' = n + 1 /\ out' = A + B + C(n) + D + A
====
