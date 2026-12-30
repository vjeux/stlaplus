---- MODULE EnabledOfOneSameName ----
\* Only one of the instance's two variables has the one with its own name in its place, once the first and once the second. So TLC has to do both.
\* warnings
EXTENDS Integers
VARIABLES v, w, n, out
J == INSTANCE EnabledOfSameNamesIn WITH v <- v, w <- v
K == INSTANCE EnabledOfSameNamesIn WITH v <- w, w <- w
Init == v \in {2, 5} /\ w \in {2, 5} /\ n = 0 /\ out = TRUE
Step(i) == n < 144 /\ n % 6 = i /\ n' = n + 1 /\ UNCHANGED <<v, w>>
I == (n \div 6) % 6
M == IF (n \div 6) % 4 < 2 THEN 2 ELSE 5
Next == \/ Step(0) /\ out' = J!E(I, M)
        \/ Step(1) /\ out' = J!G(I, M)
        \/ Step(2) /\ out' = K!E(I, M)
        \/ Step(3) /\ out' = K!G(I, M)
        \/ Step(4) /\ out' = J!W(I, M)
        \/ Step(5) /\ out' = K!W(I, M)
====
