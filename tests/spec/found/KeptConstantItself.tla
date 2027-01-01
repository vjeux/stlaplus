---- MODULE KeptConstantItself ----
EXTENDS Integers, TLC
\* K itself is the value of a variable. Its fingerprint gives TLC's own object a list, and then the members come in another order (Filled.still).
K == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
VARIABLES n, o
Init == n = 0 /\ o = [a : {1}]
Next == /\ n < 900 /\ n' = n + 1
        /\ IF n = 500 THEN o' = K ELSE IF n \in {450, 560} THEN o' \in K ELSE o' = [a : {1}]
Look == n \notin {451, 561} \/ PrintT(<<n, o>>)
====
