---- MODULE AskedByJavaInst ----
EXTENDS Integers, Sequences, TLC, Bags
VARIABLES v, w
Is(q) == q = v
E(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED SelectSeq(<<0, 1, 2, 5, 6>>, LAMBDA q : q = v))
P(i, j) == ENABLED (v' = i /\ w' = j /\ SelectSeq(<<0, 1, 2, 5, 6>>, Is)' = SelectSeq(<<0, 1, 2, 5, 6>>, Is))
T(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED SortSeq(<<3, 1, 2>>, LAMBDA p, q : p * (v - 3) < q * (v - 3)))
B(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED BagOfAll(LAMBDA q : q + v, SetToBag({1, 2})))
D(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED SelectSeq(<<0, 1, 2, 5, 6>>, LAMBDA q : Is(q) \/ q = 6))
====
