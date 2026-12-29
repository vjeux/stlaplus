---- MODULE AnswersInst ----
EXTENDS Integers, FiniteSets
CONSTANT k
VARIABLE v
F(n) == Cardinality({i \in 0..n : \E j \in 0..1 : i + j > k})
G(n) == Cardinality({i \in 0..n : \E j \in 0..1 : i + j > v})
H(n) == F(n) * 100 + F(n) * 10 + G(n)
====
