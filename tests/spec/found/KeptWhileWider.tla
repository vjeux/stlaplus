---- MODULE KeptWhileWider ----
\* The first set that TLC keeps as it was written comes in the same state in which a value needs a place in the row for the way it is written. The code has to be made again for both: it did not expect such a set, and reads other rows from now on.
EXTENDS Naturals, FiniteSets, TLC
VARIABLES s, t, n
Init == s = {} /\ t = {} /\ n = 0
Next == /\ n < 200 /\ n' = n + 1
        /\ s' = (IF n = 60 THEN {1, 2} \X {n % 3} ELSE IF n < 60 THEN {<<n % 5, 0>>} ELSE s)
        /\ \/ t' = {n % 7}
           \/ n >= 60 /\ t' = 1..0
           \/ n >= 60 /\ \E x \in s : t' = {x[1]}
Step == [][n = 100 => \E x \in s' \ {<<9, 9>>} : x[2] < 3 /\ Cardinality(s' \cup s) = 2]_<<s, t, n>>
Last == ~(n = 200 /\ t = {})
====
