---- MODULE WithInItselfIn ----
EXTENDS Integers, TLC
VARIABLES v, w
Get(a) == a + 10 * v + w
Ap(F(_), z) == F(z) + v
Ap2(F(_), z) == F(Get(z)) + F(w)
More(a) == Get(a) + Get(a + 1) + Get(a + 2)
====
