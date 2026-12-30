---- MODULE EnabledOfSameNames ----
\* An instance that puts the variable of the same name in place of each variable, as INSTANCE without WITH does: the code may do all ENABLED in it, because both have the same value in each state.
\* warnings
EXTENDS Integers
VARIABLES v, w, n, out
J == INSTANCE EnabledOfSameNamesIn
K == INSTANCE EnabledOfSameNamesMid
L == INSTANCE EnabledOfSameNamesMid WITH v <- v, w <- w
Init == v \in {2, 5} /\ w \in {2, 5} /\ n = 0 /\ out = TRUE
Step(i) == n < 162 /\ n % 9 = i /\ n' = n + 1 /\ UNCHANGED <<v, w>>
I == (n \div 9) % 6
M == IF (n \div 9) % 4 < 2 THEN 2 ELSE 5
Next == \/ Step(0) /\ out' = J!E(I, M)
        \/ Step(1) /\ out' = J!W(I, M)
        \/ Step(2) /\ out' = J!G(I, M)
        \/ Step(3) /\ out' = K!E(I, M)
        \/ Step(4) /\ out' = K!W(I, M)
        \/ Step(5) /\ out' = K!G(I, M)
        \/ Step(6) /\ out' = L!E(I, M)
        \/ Step(7) /\ out' = L!W(I, M)
        \/ Step(8) /\ out' = L!G(I, M)
====
