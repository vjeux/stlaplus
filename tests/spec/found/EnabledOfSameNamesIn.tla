---- MODULE EnabledOfSameNamesIn ----
EXTENDS Integers, Sequences
VARIABLES v, w
Is == Len(SelectSeq(<<0, 1, 2, 5, 5>>, LAMBDA q : q = v))
Iw == Len(SelectSeq(<<0, 1, 2, 5, 5>>, LAMBDA q : q = w))
Un(a) == ENABLED (v' = 1 /\ w' = 2 /\ UNCHANGED a)
E(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED Is)
W(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED Iw)
G(i, j) == ENABLED (v' = i /\ w' = j /\ Un(<<v, w>>))
H(i, j) == ENABLED (v' = i /\ w' = j /\ (IF v' = v + 1 THEN Is' = 1 ELSE w' = v'))
====
