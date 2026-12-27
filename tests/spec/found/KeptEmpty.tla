---- MODULE KeptEmpty ----
\* {} \X {1} and {1} \X {} are equal, but TLC asks the parts of a set whether something is in it: <<"a", 1>> is not in the first one, and for the second one it has to compare "a" with 1.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f
Init == n = 0 /\ f = {} \X {1}
Next == n < 9 /\ n' = n + 1 /\ f' = IF n = 4 THEN {1} \X {} ELSE f
Inv == n = 3 \/ <<"a", 1>> \notin f
====
