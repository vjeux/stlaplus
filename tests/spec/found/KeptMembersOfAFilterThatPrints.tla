---- MODULE KeptMembersOfAFilterThatPrints ----
\* K0 prints for each function. TLC goes through K1 again for each quantifier, and through K0 with it. So the members of K1 may not be kept, although nothing prints in its own condition: the second quantifier would print nothing.
EXTENDS Integers, TLC
VARIABLE x
K0 == {f \in [1..2 -> 1..2] : f[1] = 1 /\ PrintT(f)}
K1 == {f \in K0 : f[2] > 0}
ASSUME \A f \in K1 : TRUE
ASSUME \A f \in K1 : TRUE
Init == x = 0
Next == UNCHANGED x
====
