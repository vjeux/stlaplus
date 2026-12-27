---- MODULE PlainInterval ----
\* A set that is an interval at first and a list later on.
EXTENDS Naturals, Sequences, FiniteSets
VARIABLES x, n

Init == x = 1..2 /\ n = 0
Next == n < 30 /\ n' = n + 1 /\ x' = IF n % 3 = 0 THEN {1, 2} ELSE IF n % 3 = 1 THEN {<<1..2>>} ELSE {<<{1, 2}>>}
Odd == ~(n = 38)
====
