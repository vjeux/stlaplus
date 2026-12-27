---- MODULE TypedPermuted ----
\* A permutation that gives a model value another type: TLC can't sort what it makes of {k, B_1}.
EXTENDS Integers, FiniteSets, TLC
CONSTANTS A_1, k, B_1
VARIABLES n, s
Init == n = 0 /\ s = {k}
Next == n < 9 /\ n' = n + 1 /\ s' = IF n = 6 THEN {k, B_1} ELSE s
Perms == Permutations({A_1, k})
====
