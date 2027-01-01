---- MODULE AnswerWithAConstantOfAnother ----
\* CV stands for CW, by the configuration. So TLC works the body of CW out anew each time that somebody asks for CV, and nobody ever lists what D sees: {3} stays the first member, also after CW itself is listed in the fourth state. No answer may be kept here that was made from the listed one.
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
