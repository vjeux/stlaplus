---- MODULE FilterOfASetWithAndWithoutAList ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* If the set on the right is a list, TLC lists what both have in common at once, and the filter, too. If not, it keeps both as they were written.
EXTENDS Integers, FiniteSets
VARIABLES i, b, c
P == (0..9) \X (0..3)
Q == (2..12) \X (1..5)
Init == i = 0 /\ b = {} /\ c = 0
Next == /\ i < 60 /\ i' = i + 1
        /\ b' = {p \in P \cap (IF i % 3 = 1 THEN Q ELSE {<<2, 1>>, <<4, 2>>, <<i % 9, 3>>}) : p[1] + p[2] = i % 9}
        /\ c' = Cardinality({p \in P \cap (IF i % 4 = 1 THEN Q ELSE {<<2, 1>>, <<4, 2>>}) : p[1] + p[2] < i % 9})
====
