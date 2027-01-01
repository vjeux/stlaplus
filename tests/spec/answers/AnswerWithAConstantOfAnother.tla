---- MODULE AnswerWithAConstantOfAnother ----
\* TLC keeps CW as it was written until somebody asks how many members it has. Until then, FoldSet goes through it as it was written, with {3} first, and from then on in its order. CW stands in another definition, and in place of a constant.
EXTENDS Integers, Sequences, FiniteSets, TLC, FiniteSetsExt
CONSTANT CV
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
CW == {{3}} \cup (SUBSET {2, 1})
E(p) == LET j == p IN <<j, FoldSet(LAMBDA x, l : Append(l, x), <<>>, CV)>>
D(p) == LET k == p + 0 * p IN <<k, E(k)>>
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E one \in {1} : out' = <<D(one), IF n = 3 THEN Cardinality(CW) ELSE 0>>
====
