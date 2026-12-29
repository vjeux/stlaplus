---- MODULE PrimeInAnInstanceIn ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y
both == <<x, y>>
Same(a) == a >= 0 /\ UNCHANGED x
Both(a) == IF UNCHANGED both THEN 1 ELSE IF UNCHANGED <<x>> THEN 2 ELSE 3
Nxt(a) == IF a > 90 THEN 0 ELSE x' * 10 + a + y'
====
