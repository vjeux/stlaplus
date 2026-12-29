---- MODULE WithNamesOfALetIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLE v
T(a) == a + v
U(a) == IF a = 0 THEN 7 ELSE v + v
V(a) == {v, a, T(v)}
====
