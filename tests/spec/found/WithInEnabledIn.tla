---- MODULE WithInEnabledIn ----
EXTENDS Integers
VARIABLE v
T(a) == a + v
U(a) == IF a > 5 THEN 0 ELSE T(a) + v
====
