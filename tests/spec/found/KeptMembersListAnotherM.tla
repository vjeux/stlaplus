---- MODULE KeptMembersListAnotherM ----
EXTENDS Naturals
CONSTANT C
K == {f \in [1..2 -> 0..1] : f[1] = 0 /\ C = 1}
Through == \E f \in K : f[2] = 7
====
