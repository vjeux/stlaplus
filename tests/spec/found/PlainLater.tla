---- MODULE PlainLater ----
\* A value is written in another way than the first one that is equal to it, but only after 30 states: then all rows get places for the forms.
EXTENDS Naturals, Sequences, FiniteSets
VARIABLES x, n

Init == x = {} /\ n = 0
Next == n < 40 /\ n' = n + 1 /\ x' = IF n = 30 THEN 1..0 ELSE IF n % 2 = 0 THEN {} ELSE {<<n % 3>>}
Odd == ~(n = 38)
====
