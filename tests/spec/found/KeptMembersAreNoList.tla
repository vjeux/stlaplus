---- MODULE KeptMembersAreNoList ----
\* A quantifier goes through all members of K, and that gives K no list in TLC. So the question for a set of three strings still goes to SUBSET {1, 2}, which compares "a" with a number and fails. A list of K has no member with three elements, and would say FALSE.
EXTENDS Integers, TLC
VARIABLE x
K == {s \in SUBSET {1, 2} : 1 \in s}
ASSUME \A s \in K : 1 \in s
ASSUME PrintT({"a", "b", "c"} \in K)
Init == x = 0
Next == UNCHANGED x
====
