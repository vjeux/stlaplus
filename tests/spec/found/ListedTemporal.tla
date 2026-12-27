---- MODULE ListedTemporal ----
\* As ListedTooEarly, with the error in a temporal property: the text of the first error lists f, so the next error has another text.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
f[i \in 0..3] == IF i = 0 THEN 1 ELSE 2 * f[i - 1]
Init == n = 0 /\ x = 0
Next == n < 60 /\ n' = n + 1 /\ x' = 0
Spec == Init /\ [][Next]_<<n, x>> /\ WF_n(Next)
Late == <>(n > 50 /\ f[n] = 1)
====
