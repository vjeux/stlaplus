---- MODULE KeptMembersListAnother ----
\* The same with a constant filter: its members were kept while a definition of the module before was worked out, and U has its value only later. TLC works out the condition of K for each function again, and so lists U.
EXTENDS KeptMembersListAnotherM, FiniteSets, TLC
VARIABLE x
U == UNION {{3, 0}, 1..2}
Op == IF U = {0, 1, 2, 3} THEN 1 ELSE 2
Init == x = (\E f \in K : f[2] = 7) /\ Cardinality({y \in U : PrintT(y)}) = 4
Next == UNCHANGED x
====
