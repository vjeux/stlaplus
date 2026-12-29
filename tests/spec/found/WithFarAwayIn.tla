---- MODULE WithFarAwayIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k
VARIABLE v
A(a) == a + v
B(a) == A(a) + A(a + 1)
C(a) == B(a) + B(a * 2) + B(a * 3)
D(a) == C(a) + C(a + 1) + C(a + 2) + C(a + 3) + C(a + 4)
E(a) == D(a) + D(a + 1) + D(a + 2) + D(a + 3)
Z(a) == a * 2
Y(a) == Z(Z(a)) + k
RECURSIVE R(_)
R(n) == IF n <= 0 THEN v ELSE R(n - 1) + k
====
