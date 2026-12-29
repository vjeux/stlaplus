---- MODULE KeptMembersOfAFilterWithAnotherList ----
\* When U = U has given U a list, {2} comes only once in K, too. Whoever keeps the members of K from the first quantifier has it twice.
EXTENDS Integers, TLC
VARIABLE x
U == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
K == {s \in U : 2 \in s}
ASSUME \A s \in K : TRUE
ASSUME U = U
Init == x \in K
Next == UNCHANGED x
====
