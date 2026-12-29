---- MODULE DivisorOfARecord ----
\* Only some of the records have the divisor. In the others there is a 0 in its place.
EXTENDS Integers
VARIABLES n, r, a
Init == n = 0 /\ r = [k |-> 0] /\ a = 0
Next == n < 2000 /\ n' = n + 1 /\ r' = (IF n % 3 = 0 THEN [k |-> 0] ELSE [k |-> 1, d |-> 1 + ((n * 7) % 900)]) /\ a' = IF r.k = 1 THEN (n + 700) \div r.d ELSE 0
====
