---- MODULE SymmetryOfNamesWithOneHash ----
\* t_Aa and t_BB have the same hash in Java, so TLC compares two permutations of which only one changes a value, and fails with a NullPointerException. It does so in the last round, where no new permutation comes any more.
EXTENDS TLC
CONSTANT S
VARIABLE x
Init == x \in S
Next == x' \in S
Perms == Permutations(S)
====
