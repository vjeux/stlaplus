---- MODULE WithSelectionsIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT k
VARIABLE v
Ok(a) == a > v
S(l) == SelectSeq(l, Ok)
S2(l) == SelectSeq(l, LAMBDA z : z # v /\ z # k)
F == [i \in 1..3 |-> i + v]
C == CHOOSE i \in 0..9 : i > v
M(a) == {i \in SUBSET {1, 2} : Cardinality(i) = v \/ a \in i}
R == [a |-> v, b |-> k]
====
