---- MODULE ConstantOfBothFails4a ----
EXTENDS Integers
CONSTANT c
D(x) == c + x
E(x, y) == IF c > 100 THEN 0 ELSE D(y) + x
F(x) == LET a == x IN D(a) + E(x, a)
====
