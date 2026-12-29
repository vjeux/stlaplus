---- MODULE WithPassedOnIn ----
EXTENDS Integers, FiniteSets, Sequences, TLC
CONSTANT k
VARIABLE v
Get(a) == IF a > 5 THEN v ELSE v + a + k
Deep(a) == IF a > 5 THEN Get(a) ELSE Get(a) + Get(a + 1)
Hand(F(_), a) == F(k) + F(a)
Pair(a) == \E <<q, r>> \in {<<k, k>>, <<a, a + 1>>} : Get(q) + Deep(r) > 6
Fcns(a) == {f \in [{a, a + 1} -> {0, 1}] : f[a] + Get(f[a + 1]) = Deep(a) - v - a}
Both(a) == Hand(Get, a) + Hand(LAMBDA z : Get(z) + Deep(a), a)
Text(a) == ToString(Get(a)) \o ToString(<<Deep(a), Hand(Deep, 1)>>)
Two(a) == {Get(q) + r : q \in 0..1, r \in {a, Get(a)}}
====
