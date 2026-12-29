---- MODULE WithOperatorsIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT F(_), k
VARIABLE v
D(a) == F(a) + v + k
E(a) == IF a > 1 THEN F(D(a)) ELSE k
G(a) == LET F2(b) == F(b) + a IN F2(v)
====
