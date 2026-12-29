---- MODULE KeptValueListsAnother ----
\* C <- Op: TLC works Op out again at each use, and the comparison in it lists U, which it keeps as it was written until then. So the filter finds the members of U in order. We took a value of Op that we had kept, and U kept its order: 0, 3, 1, 2. When that value was looked at, U had none of its own yet.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS C, D
VARIABLE x
U == UNION {{3, 0}, 1..2}
V == {3, 0} \cup UNION {{2, 1}}
Op == IF U = {0, 1, 2, 3} THEN 1 ELSE 2
Op2 == Cardinality(V)
Init == x = <<C, D>> /\ Cardinality({y \in U : PrintT(<<"U", y>>)}) = 4
Next == UNCHANGED x /\ Cardinality({y \in V : PrintT(<<"V", y>>)}) = 4
====
