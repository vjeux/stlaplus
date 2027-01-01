---- MODULE KeptConstantInAField ----
EXTENDS Integers, TLC
\* K in a field of a state gets a list there, in TLC too. So \E takes its members in another order from then on, and TLC has to do that step itself (Terms.calm1).
K == (SUBSET {1, 2}) \cup (SUBSET {2, 3})
VARIABLES n, o
Init == n = 0 /\ o = [a : {1}]
Next == /\ n < 900 /\ n' = n + 1
        /\ IF n = 500 THEN o' = [a : K] ELSE IF n \in {450, 560} THEN o' \in K ELSE o' = [a : {1}]
Look == n \notin {451, 501, 561} \/ PrintT(<<n, o>>)
====
