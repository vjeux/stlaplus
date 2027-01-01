---- MODULE AnswerWithAConstantThatHasOneInIt ----
\* TLC keeps CW as it was written until somebody asks how many members it has. Until then, FoldSet goes through it as it was written, with {3} first, and from then on in its order. CW is a field of a record.
EXTENDS Integers, Sequences, FiniteSets, TLC, FiniteSetsExt
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
CW == {{3}} \cup (SUBSET {2, 1})
CR == [a |-> CW, b |-> 1]
D(p) == LET k == p IN <<k, FoldSet(LAMBDA x, l : Append(l, x), <<>>, CR.a)>>
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E one \in {1} : out' = <<D(one), IF n = 3 THEN Cardinality(CR.a) ELSE 0>>
====
