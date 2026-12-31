---- MODULE ByChanceThroughALambda ----
EXTENDS Integers, Sequences, TLC
CONSTANT C
VARIABLE n
OpC == RandomElement(1..1000000)
Two(F(_), z) == F(z) + F(z)
Twice(p) == p + p + n
Same(p) == p = p + 0 * n
Keeps(p) == LET k == p IN k + Two(LAMBDA y : y + C, 1) * 2
Asked == [][Same(Two(LAMBDA y : y + C, 1))']_n
Init == n = 0
Next == n < 3 /\ n' = n + 1 /\ TRUE
====
