---- MODULE LoopWithAConstantThatGetsListed ----
\* TLC keeps CW as it was written until somebody asks how many members it has. Until then, FoldSet goes through it as it was written, with {3} first, and from then on in its order. Two loops come to it: one itself, the other one through a definition.
EXTENDS Integers, Sequences, FiniteSets, TLC, FiniteSetsExt
VARIABLES n, out
CW == {{3}} \cup (SUBSET {2, 1})
All == FoldSet(LAMBDA x, l : Append(l, x), <<>>, CW)
At(k) == FoldSet(LAMBDA x, l : Append(l, x), <<>>, CW)[k]
D(p) == {k \in 1..5 : FoldSet(LAMBDA x, l : Append(l, x), <<>>, CW)[k] = {3} /\ p = 1}
E(p) == {k \in 1..5 : At(k) = {3} /\ p = 1}
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E one \in {1} : out' = <<D(one), E(one), IF n = 3 THEN Cardinality(CW) ELSE 0>>
====
