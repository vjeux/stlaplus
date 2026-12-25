---- MODULE Forms ----
EXTENDS Naturals, FiniteSets
VARIABLES n, s
Init == n = 0 /\ s = [i \in 0..7 |-> {}]
Next == n < 120000 /\ n' = n + 1 /\ s' = IF n % 250 = 0 THEN [s EXCEPT ![(n \div 250) % 8] = {n \div 2000}] ELSE s
Inv == n < 119990 \/ Cardinality(s[3]) = 1
====
