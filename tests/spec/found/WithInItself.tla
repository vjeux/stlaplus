---- MODULE WithInItself ----
\* The module extends the one that it has instances of, so v and w are the same symbols inside and outside. TLC looks for the names of a LAMBDA where it is used: inside of the instance.
EXTENDS WithInItselfIn
VARIABLE out
J == INSTANCE WithInItselfIn WITH v <- v + 1, w <- v
K == INSTANCE WithInItselfIn WITH v <- w, w <- v
P(p) == INSTANCE WithInItselfIn WITH v <- p, w <- v + p
Mine(q) == 100 * q + v
A(a) == a + J!Get(a) + K!Get(a)
B(a) == a + P(a)!Ap(LAMBDA q : 10 * q + v, 1)
C(a) == a + P(a)!Ap(Mine, 1) + J!Ap2(Mine, a)
D(a) == IF a > 50 THEN 0 ELSE P(a + 3)!Ap2(LAMBDA q : q + w, 1) + K!More(a)
Hi(F(_), a) == F(a) + P(a)!Get(F(a))
E(a) == Hi(LAMBDA q : q + v + a, a) + Hi(Mine, a)
Init == v = 1 /\ w = 5 /\ out = <<>>
Next == v < 5 /\ v' = v + 1 /\ w' = (w * 3) % 7 /\ out' = <<A(v), B(w), C(v), D(w), E(v), P(v)!More(1)>>
====
