---- MODULE EnabledOfSameNames2 ----
\* The same names, but v is a definition here: another value than the instance's own v in the next state. In K and L, only one of the two variables has its own name. So TLC has to do all of them.
\* warnings
EXTENDS Integers
VARIABLES x, w, n, out
v == w
J == INSTANCE EnabledOfSameNamesIn
K == INSTANCE EnabledOfSameNamesIn WITH v <- w, w <- w
L == INSTANCE EnabledOfSameNamesIn WITH v <- v, w <- x
Init == x \in {2, 5} /\ w \in {2, 5} /\ n = 0 /\ out = TRUE
Step(i) == n < 90 /\ n % 5 = i /\ n' = n + 1 /\ UNCHANGED <<x, w>>
I == (n \div 5) % 6
M == IF (n \div 5) % 4 < 2 THEN 2 ELSE 5
Next == \/ Step(0) /\ out' = J!E(I, M)
        \/ Step(1) /\ out' = J!G(I, M)
        \/ Step(2) /\ out' = K!E(I, M)
        \/ Step(3) /\ out' = K!G(I, M)
        \/ Step(4) /\ out' = L!E(I, M)
====
