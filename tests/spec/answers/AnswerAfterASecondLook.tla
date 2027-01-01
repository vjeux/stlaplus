---- MODULE AnswerAfterASecondLook ----
\* Z calls the constant Op, and J hands Later on in its place: so Z counts as a definition that asks for the next state, until it has its value. Then all definitions are looked at once more, and CW has its value by now, too: D depends on it all the same, and CW gets listed in the fourth state.
EXTENDS Integers, Sequences, FiniteSets, TLC, FiniteSetsExt
CONSTANT Op(_)
VARIABLES n, out
Later(y) == y'
Twice(y) == 2 * y
Z == Op(3)
J(F(_)) == INSTANCE AnswerAfterASecondLooka WITH Op <- F
CW == {{3}} \cup (SUBSET {2, 1})
D(p) == LET k == p IN <<k, FoldSet(LAMBDA x, l : Append(l, x), <<>>, CW)>>
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E one \in {1} : out' = <<D(one), IF n = 3 THEN Cardinality(CW) ELSE 0, Z>>
        /\ J(Later)!Asks(n) = n + 1
====
